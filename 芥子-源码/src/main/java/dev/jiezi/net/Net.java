package dev.jiezi.net;

import dev.jiezi.Jiezi;
import dev.jiezi.world.Deeds;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

public final class Net {
    /** 客户端在小世界上做的一个动作；at 已换算为大世界坐标。 */
    public record Act(byte kind, BlockPos seat, Vec3 at, int ref) implements CustomPacketPayload {
        public static final byte POKE = 0, GRAB = 1, CARRY = 2, DROP = 3, GIVE = 4, TAKE = 5, ENTER = 6, TURNED = 7, SUNRISE = 8;
        public static final Type<Act> TYPE = new Type<>(Jiezi.id("act"));
        public static final StreamCodec<FriendlyByteBuf, Act> CODEC = StreamCodec.of(
                (b, a) -> { b.writeByte(a.kind); b.writeBlockPos(a.seat); b.writeVec3(a.at); b.writeVarInt(a.ref); },
                b -> new Act(b.readByte(), b.readBlockPos(), b.readVec3(), b.readVarInt()));
        @Override public Type<Act> type() { return TYPE; }
    }
    /** 服务器告诉周围的人：有一只手伸了进来。 */
    public record Reach(byte kind, BlockPos seat, int player, Vec3 at, int ref) implements CustomPacketPayload {
        public static final Type<Reach> TYPE = new Type<>(Jiezi.id("reach"));
        public static final StreamCodec<FriendlyByteBuf, Reach> CODEC = StreamCodec.of(
                (b, a) -> { b.writeByte(a.kind); b.writeBlockPos(a.seat); b.writeVarInt(a.player); b.writeVec3(a.at); b.writeVarInt(a.ref); },
                b -> new Reach(b.readByte(), b.readBlockPos(), b.readVarInt(), b.readVec3(), b.readVarInt()));
        @Override public Type<Reach> type() { return TYPE; }
    }
    /** 入 / 出。 */
    public record Travel(boolean in, BlockPos seat, Vec3 dest, float yaw) implements CustomPacketPayload {
        public static final Type<Travel> TYPE = new Type<>(Jiezi.id("travel"));
        public static final StreamCodec<FriendlyByteBuf, Travel> CODEC = StreamCodec.of(
                (b, a) -> { b.writeBoolean(a.in); b.writeBlockPos(a.seat); b.writeVec3(a.dest); b.writeFloat(a.yaw); },
                b -> new Travel(b.readBoolean(), b.readBlockPos(), b.readVec3(), b.readFloat()));
        @Override public Type<Travel> type() { return TYPE; }
    }
    /** 大地一震。 */
    public record Thud(Vec3 at, float radius, float power) implements CustomPacketPayload {
        public static final Type<Thud> TYPE = new Type<>(Jiezi.id("thud"));
        public static final StreamCodec<FriendlyByteBuf, Thud> CODEC = StreamCodec.of(
                (b, a) -> { b.writeVec3(a.at); b.writeFloat(a.radius); b.writeFloat(a.power); }, b -> new Thud(b.readVec3(), b.readFloat(), b.readFloat()));
        @Override public Type<Thud> type() { return TYPE; }
    }
    /** 该不该提醒这个人回头。 */
    public record Innocent(boolean value) implements CustomPacketPayload {
        public static final Type<Innocent> TYPE = new Type<>(Jiezi.id("innocent"));
        public static final StreamCodec<FriendlyByteBuf, Innocent> CODEC = StreamCodec.of((b, a) -> b.writeBoolean(a.value), b -> new Innocent(b.readBoolean()));
        @Override public Type<Innocent> type() { return TYPE; }
    }
    private Net() {}
    public static void register() {
        PayloadTypeRegistry.playC2S().register(Act.TYPE, Act.CODEC);
        PayloadTypeRegistry.playS2C().register(Reach.TYPE, Reach.CODEC);
        PayloadTypeRegistry.playS2C().register(Travel.TYPE, Travel.CODEC);
        PayloadTypeRegistry.playS2C().register(Thud.TYPE, Thud.CODEC);
        PayloadTypeRegistry.playS2C().register(Innocent.TYPE, Innocent.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Act.TYPE, (a, c) -> Deeds.act(c.player(), a));
    }
}
