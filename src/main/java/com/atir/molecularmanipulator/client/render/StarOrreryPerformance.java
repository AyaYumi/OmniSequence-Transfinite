package com.atir.molecularmanipulator.client.render;

import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL33;

/** Non-blocking render telemetry used to tune distant nebula sampling. */
final class StarOrreryPerformance {
    static final Timer NEBULA = new Timer();
    private static int pressure, overload, relief;
    private StarOrreryPerformance() {}
    static void finishFrame() {
        NEBULA.poll();
    }

    // Two timestamps do not conflict with another mod's active elapsed-time query.
    static final class Timer {
        private int start, end;
        private boolean pending, active;
        private long average;
        void begin() {
            if (pending || active || !GL.getCapabilities().OpenGL33) return;
            if (start == 0) {
                if (GL15.glGetQueryi(GL33.GL_TIMESTAMP, GL15.GL_QUERY_COUNTER_BITS) == 0) return;
                start = GL15.glGenQueries();
                end = GL15.glGenQueries();
            }
            GL33.glQueryCounter(start, GL33.GL_TIMESTAMP);
            active = true;
        }
        void end() {
            if (!active) return;
            GL33.glQueryCounter(end, GL33.GL_TIMESTAMP);
            pending = true;
            active = false;
        }
        void poll() {
            if (!pending || GL15.glGetQueryObjecti(end, GL15.GL_QUERY_RESULT_AVAILABLE) == 0) return;
            long elapsed = GL33.glGetQueryObjecti64(end, GL15.GL_QUERY_RESULT)
                    - GL33.glGetQueryObjecti64(start, GL15.GL_QUERY_RESULT);
            pending = false;
            if (elapsed < 0 || elapsed > 200_000_000L) return;
            average = ema(average, elapsed);
            budget(average);
        }
        void clear() {
            if (start != 0) {
                GL15.glDeleteQueries(start);
                GL15.glDeleteQueries(end);
            }
            start = end = 0;
            pending = active = false;
            average = 0;
        }
    }

    static void budget(long ns) {
        overload = ns > 3_500_000L ? overload + 1 : 0;
        relief = ns < 2_000_000L ? relief + 1 : 0;
        if (overload >= 12) { pressure = Math.min(2, pressure + 1); overload = 0; }
        if (relief >= 45) { pressure = Math.max(0, pressure - 1); relief = 0; }
    }
    static int pressure() { return pressure; }
    static void clear() {
        NEBULA.clear();
        pressure = overload = relief = 0;
    }
    private static long ema(long previous, long sample) { return previous == 0 ? sample : (previous * 7 + sample) / 8; }
}
