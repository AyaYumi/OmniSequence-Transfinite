package com.atir.molecularmanipulator.world.gravity;

import com.atir.molecularmanipulator.MolecularManipulator;
import java.util.function.Supplier;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class GravityAttachment implements AttachmentSyncHandler<Direction> {
    public static final DeferredRegister<AttachmentType<?>> TYPES = DeferredRegister.create(
            NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MolecularManipulator.MOD_ID);
    public static final Supplier<AttachmentType<Direction>> DOWN = TYPES.register("gravity_direction",
            () -> AttachmentType.builder(() -> Direction.DOWN).sync(new GravityAttachment()).build());

    private GravityAttachment() {}

    @Override
    public boolean sendToPlayer(IAttachmentHolder holder, ServerPlayer to) {
        // The player's saved frame can be restored before the game listener is attached.
        return to.connection != null;
    }

    @Override
    public void write(RegistryFriendlyByteBuf buf, Direction down, boolean initialSync) {
        Direction.STREAM_CODEC.encode(buf, down);
    }

    @Override
    public Direction read(IAttachmentHolder holder, RegistryFriendlyByteBuf buf, Direction previousValue) {
        var down = Direction.STREAM_CODEC.decode(buf);
        // Apply immediately so the local and tracked players' bounds use the synchronized frame.
        if (holder instanceof GravityPlayerAccess access) access.omnisequence$gravity(down);
        return down;
    }
}
