package com.atir.molecularmanipulator.client.render;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryUtil;

/**
 * CPU-only work for one already sealed sorting domain. No task retains a mesh, a live vertex
 * view, a caller's SortState, a shared ByteBufferBuilder, or rendering/GL state.
 */
public final class SealedQuadSorting {
    private static final int MAX_CACHED_QUADS = 65536;
    private static final boolean LITTLE_ENDIAN = ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN;
    private static final ThreadLocal<Vector3f[]> WORKER_CENTROIDS = ThreadLocal.withInitial(() -> new Vector3f[0]);

    private SealedQuadSorting() {}

    /** Match MeshData's diagonal midpoint, including its float arithmetic (not a four-corner average). */
    static MeshData.SortState capture(ByteBuffer vertices, MeshData.DrawState draw) {
        return capture(vertices, draw, quadCount(vertices, draw), null, true);
    }

    private static int quadCount(ByteBuffer vertices, MeshData.DrawState draw) {
        if (!GpuEffectSorting.owns(draw))
            throw new IllegalArgumentException("Expected the owned compact quad format");
        if (draw.vertexCount() < 0 || (long) draw.vertexCount() * draw.format().getVertexSize() > vertices.remaining())
            throw new IllegalArgumentException("Incomplete compact vertex buffer");
        return draw.vertexCount() / 4;
    }

    /** A non-null positions array belongs only to the budgeted worker, never to the public SortState. */
    private static MeshData.SortState capture(ByteBuffer vertices, MeshData.DrawState draw, int quads, float[] positions,
            boolean publishState) {
        int stride = draw.format().getVertexSize();
        var centroids = publishState ? new Vector3f[quads] : null;
        long start = MemoryUtil.memAddress(vertices);
        for (int quad = 0; quad < quads; quad++) {
            long first = start + (long) quad * stride * 4;
            long opposite = first + stride * 2L;
            float x = (MemoryUtil.memGetFloat(first) + MemoryUtil.memGetFloat(opposite)) / 2F;
            float y = (MemoryUtil.memGetFloat(first + 4) + MemoryUtil.memGetFloat(opposite + 4)) / 2F;
            float z = (MemoryUtil.memGetFloat(first + 8) + MemoryUtil.memGetFloat(opposite + 8)) / 2F;
            if (publishState) centroids[quad] = new Vector3f(x, y, z);
            if (positions != null) {
                positions[quad * 3] = x;
                positions[quad * 3 + 1] = y;
                positions[quad * 3 + 2] = z;
            }
        }
        return publishState ? new MeshData.SortState(centroids, draw.indexType()) : null;
    }

    /** A rejected enqueue still returns the captured state, so synchronous fallback need not recapture. */
    record Captured(MeshData.SortState state, Job job) {}

    /** Same sorting call and index pattern as SortState, without MutableLong/IntConsumer per-index dispatch. */
    static ByteBufferBuilder.Result sortNow(MeshData.SortState state, ByteBufferBuilder destination, VertexSorting sorting) {
        return write(destination, sorting.sort(state.centroids()), state.indexType());
    }

    private static ByteBufferBuilder.Result write(ByteBufferBuilder destination, int[] order, VertexFormat.IndexType type) {
        long pointer = destination.reserve(indexBytes(order.length, type));
        // Narrow before duplicating the index so its upper bits cannot leak into the second lane.
        if (LITTLE_ENDIAN && type == VertexFormat.IndexType.SHORT) {
            for (int quad : order) {
                int first = (quad * 4) & 0xFFFF;
                int pair = first | (first << 16);
                MemoryUtil.memPutInt(pointer, pair + 0x00010000);
                MemoryUtil.memPutInt(pointer + 4, pair + 0x00020002);
                MemoryUtil.memPutInt(pointer + 8, pair + 3);
                pointer += 12;
            }
        } else if (LITTLE_ENDIAN && type == VertexFormat.IndexType.INT) {
            for (int quad : order) {
                long first = Integer.toUnsignedLong(quad * 4);
                long pair = first | (first << 32);
                MemoryUtil.memPutLong(pointer, pair + 0x100000000L);
                MemoryUtil.memPutLong(pointer + 8, pair + 0x200000002L);
                MemoryUtil.memPutLong(pointer + 16, pair + 3);
                pointer += 24;
            }
        } else if (type == VertexFormat.IndexType.SHORT) {
            for (int quad : order) {
                int first = quad * 4;
                MemoryUtil.memPutShort(pointer, (short) first);
                MemoryUtil.memPutShort(pointer + 2, (short) (first + 1));
                MemoryUtil.memPutShort(pointer + 4, (short) (first + 2));
                MemoryUtil.memPutShort(pointer + 6, (short) (first + 2));
                MemoryUtil.memPutShort(pointer + 8, (short) (first + 3));
                MemoryUtil.memPutShort(pointer + 10, (short) first);
                pointer += 12;
            }
        } else if (type == VertexFormat.IndexType.INT) {
            for (int quad : order) {
                int first = quad * 4;
                MemoryUtil.memPutInt(pointer, first);
                MemoryUtil.memPutInt(pointer + 4, first + 1);
                MemoryUtil.memPutInt(pointer + 8, first + 2);
                MemoryUtil.memPutInt(pointer + 12, first + 2);
                MemoryUtil.memPutInt(pointer + 16, first + 3);
                MemoryUtil.memPutInt(pointer + 20, first);
                pointer += 24;
            }
        } else throw new IllegalArgumentException("Unsupported quad index type: " + type);
        return destination.build();
    }

    private static int indexBytes(int quads, VertexFormat.IndexType type) {
        return Math.multiplyExact(Math.multiplyExact(quads, 6), type.bytes);
    }

    /** Conservative charge includes both centroid representations, sorting scratch and native indices. */
    static long reservationBytes(MeshData.SortState state) {
        return reservationBytes(state.centroids().length, state.indexType());
    }

    static long reservationBytes(int quads, VertexFormat.IndexType type) {
        return 4096L + quads * (96L + 6L * type.bytes);
    }

    private record Snapshot(float[] positions, int count, VertexFormat.IndexType type, VertexSorting sorting) {
        static Snapshot copy(MeshData.SortState state, VertexSorting sorting) {
            var source = state.centroids();
            float[] positions = new float[Math.multiplyExact(source.length, 3)];
            for (int index = 0; index < source.length; index++) {
                var value = source[index];
                positions[index * 3] = value.x;
                positions[index * 3 + 1] = value.y;
                positions[index * 3 + 2] = value.z;
            }
            return new Snapshot(positions, source.length, state.indexType(), sorting);
        }

        private Vector3f[] workerCentroids() {
            boolean reusable = count <= MAX_CACHED_QUADS && GpuEffectSorting.asyncSafe(sorting);
            var cached = reusable ? WORKER_CENTROIDS.get() : null;
            var values = cached == null ? new Vector3f[count]
                    : cached.length == count ? cached : Arrays.copyOf(cached, count);
            int initialized = cached == null ? 0 : Math.min(count, cached.length);
            for (int index = 0; index < initialized; index++) {
                values[index].set(positions[index * 3], positions[index * 3 + 1], positions[index * 3 + 2]);
            }
            for (int index = initialized; index < count; index++) {
                values[index] = new Vector3f(positions[index * 3], positions[index * 3 + 1], positions[index * 3 + 2]);
            }
            if (reusable && count > cached.length) WORKER_CENTROIDS.set(values);
            return values;
        }

        OwnedIndices sort() {
            // The compatibility SortState is public and mutable. Even its Vector3f objects must
            // not alias these task-owned vectors. Construct the second representation off-thread.
            var centroids = workerCentroids();
            int[] order = sorting.sort(centroids); // Call the captured implementation, not a reconstructed comparator.
            var storage = new ByteBufferBuilder(Math.max(1, indexBytes(order.length, type)));
            try {
                return new OwnedIndices(storage, write(storage, order, type));
            } catch (RuntimeException | Error failure) {
                storage.close();
                throw failure;
            }
        }
    }

    private record OwnedIndices(ByteBufferBuilder storage, ByteBufferBuilder.Result result) implements AutoCloseable {
        @Override public void close() {
            try { if (result != null) result.close(); }
            finally { storage.close(); }
        }
    }

    /**
     * Non-cancellable task ownership. Access/close happen on the mesh owner thread, never the worker.
     * A returned Result is valid until close, just like an ordinary MeshData's index view.
     */
    public static final class Job implements AutoCloseable {
        private final Pool owner;
        private final long bytes;
        private final float[] positions;
        private final CompletableFuture<OwnedIndices> completion = new CompletableFuture<>();
        private boolean closed;

        private Job(Pool owner, long bytes, float[] positions) {
            this.owner = owner;
            this.bytes = bytes;
            this.positions = positions;
        }

        private void run(Snapshot snapshot) {
            try { completion.complete(snapshot.sort()); }
            catch (Throwable failure) { completion.completeExceptionally(failure); }
        }

        public synchronized ByteBufferBuilder.Result result() {
            if (closed) throw new IllegalStateException("Sealed quad sorting has been released");
            return completion.join().result();
        }

        private synchronized void awaitCompletion() {
            if (closed) return;
            try { completion.join(); }
            catch (CompletionException failed) { /* The mesh reader reports failure; shutdown still drains every job. */ }
        }

        /** The mesh retains its result across pool shutdown, and releases it only on replacement/close. */
        @Override public synchronized void close() {
            if (closed) return;
            try {
                OwnedIndices output;
                try { output = completion.join(); }
                catch (CompletionException failed) { return; } // result() reports failures; disposal still drains every job.
                output.close();
            } finally {
                closed = true;
                owner.release(this);
            }
        }
    }

    /** Bounded by both domain count and retained bytes, including already completed but undrawn jobs. */
    static final class Pool implements AutoCloseable {
        private final ExecutorService workers;
        private final int maxJobs;
        private final long maxBytes;
        private final Set<Job> active = new HashSet<>();
        // One idle slab per size class; no worker-visible storage is recycled
        // until completion is joined and the owning mesh releases the job.
        private final float[][] idle = new float[Integer.numberOfTrailingZeros(MAX_CACHED_QUADS) + 1][];
        private long reservedBytes;
        private boolean closed;

        Pool(ExecutorService workers, int maxJobs, long maxBytes) {
            this.workers = workers;
            this.maxJobs = maxJobs;
            this.maxBytes = maxBytes;
        }

        /** Check budget before allocating; finish capture on the caller thread before scheduling or publication. */
        Captured tryCapture(ByteBuffer vertices, MeshData.DrawState draw, VertexSorting sorting) {
            return tryCapture(vertices, draw, sorting, true);
        }

        synchronized Captured tryCapture(ByteBuffer vertices, MeshData.DrawState draw, VertexSorting sorting,
                boolean publishState) {
            int quads = quadCount(vertices, draw);
            long bytes = reservationBytes(quads, draw.indexType());
            if (!hasCapacity(bytes)) return null;
            // Keep the monitor through capture and enqueue: neither another capture nor shutdown
            // can take this budget. Failed allocations/capture leave no registered reservation.
            int capacity = quads < 2 || quads > MAX_CACHED_QUADS ? quads : Integer.highestOneBit(quads - 1) << 1;
            int slot = Integer.numberOfTrailingZeros(capacity);
            float[] positions = null;
            if (capacity > 0 && capacity <= MAX_CACHED_QUADS) {
                positions = idle[slot];
                idle[slot] = null;
            }
            if (positions == null) positions = new float[Math.multiplyExact(capacity, 3)];
            var state = capture(vertices, draw, quads, positions, publishState);
            return new Captured(state, submit(new Snapshot(positions, quads, draw.indexType(), sorting), bytes));
        }

        /** Compatibility entry point for already captured states; the mesh seal uses tryCapture instead. */
        synchronized Job trySubmit(MeshData.SortState state, VertexSorting sorting) {
            long bytes = reservationBytes(state);
            if (!hasCapacity(bytes)) return null;
            // Copy before publishing the SortState or scheduling. The executor cannot observe live caller memory.
            return submit(Snapshot.copy(state, sorting), bytes);
        }

        private boolean hasCapacity(long bytes) {
            return !closed && active.size() < maxJobs && bytes <= maxBytes - reservedBytes;
        }

        /** Called only under the pool monitor, with an entirely private snapshot. */
        private Job submit(Snapshot snapshot, long bytes) {
            var job = new Job(this, bytes, snapshot.positions);
            active.add(job);
            reservedBytes += bytes;
            try {
                workers.execute(() -> job.run(snapshot));
                return job;
            } catch (RejectedExecutionException | SecurityException unavailable) {
                job.completion.completeExceptionally(unavailable);
                job.close();
                return null;
            } catch (RuntimeException | Error failure) {
                job.completion.completeExceptionally(failure);
                job.close();
                throw failure;
            }
        }

        private synchronized void release(Job job) {
            if (!active.remove(job)) return;
            reservedBytes -= job.bytes;
            int capacity = job.positions.length / 3;
            if (!closed && capacity <= MAX_CACHED_QUADS && Integer.bitCount(capacity) == 1
                    && capacity * 12L <= maxBytes / 8) {
                idle[Integer.numberOfTrailingZeros(capacity)] = job.positions;
            }
        }

        synchronized boolean isClosed() { return closed; }
        synchronized int activeJobs() { return active.size(); }
        synchronized long reservedBytes() { return reservedBytes; }

        @Override public void close() {
            ArrayList<Job> jobs;
            synchronized (this) {
                closed = true;
                Arrays.fill(idle, null);
                jobs = new ArrayList<>(active);
            }
            // Join writers without invalidating index storage still owned by sealed, undrawn meshes.
            Throwable failure = null;
            try {
                for (var job : jobs) {
                    try { job.awaitCompletion(); }
                    catch (RuntimeException | Error error) {
                        if (failure == null) failure = error;
                        else if (error != failure) failure.addSuppressed(error);
                    }
                }
            } finally { workers.shutdown(); }
            if (failure instanceof RuntimeException error) throw error;
            if (failure instanceof Error error) throw error;
        }
    }
}
