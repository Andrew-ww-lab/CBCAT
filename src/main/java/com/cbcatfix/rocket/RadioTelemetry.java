package com.cbcatfix.rocket;

import com.cbcatfix.CbcatFix;
import com.radiologistics.create.block.MainComputerBlockEntity;
import com.radiologistics.create.node.NodeGraph;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Live preview for the editor's private graph, independent of server-side node execution. */
public final class RadioTelemetry {
    private static final Map<ServerPlayer, Long> NEXT_QUERY = new WeakHashMap<>();

    private RadioTelemetry() {}

    public interface View {
        void cbcatfix$receive(Snapshot data);
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
            .playToServer(Query.TYPE, Query.CODEC, (query, context) -> {
                if (context.player() instanceof ServerPlayer player) query.answer(player);
            })
            .playToClient(Snapshot.TYPE, Snapshot.CODEC, (snapshot, context) -> Client.receive(snapshot));
    }

    public static void request(BlockPos pos, NodeGraph graph) {
        for (var node : graph.getNodes().values()) {
            if (RocketNode.Kind.TELEMETRY.type.equals(node.getType())) {
                PacketDistributor.sendToServer(new Query(pos));
                return;
            }
        }
    }

    private record Query(BlockPos pos) implements CustomPacketPayload {
        static final Type<Query> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CbcatFix.MOD_ID, "query_telemetry"));
        static final StreamCodec<FriendlyByteBuf, Query> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Query::pos, Query::new);
        @Override public Type<Query> type() { return TYPE; }

        void answer(ServerPlayer player) {
            var level = player.serverLevel();
            long time = level.getGameTime();
            if (time < NEXT_QUERY.getOrDefault(player, 0L)) return;
            NEXT_QUERY.put(player, time + 3);
            var rows = player.mayBuild() && player.canInteractWithBlock(pos, 1) && level.hasChunkAt(pos)
                    && level.getBlockEntity(pos) instanceof MainComputerBlockEntity computer
                ? RadioLink.snapshot(computer) : List.<RadioLink.Report>of();
            PacketDistributor.sendToPlayer(player, new Snapshot(pos, rows));
        }
    }

    public record Snapshot(BlockPos pos, List<RadioLink.Report> rows) implements CustomPacketPayload {
        static final Type<Snapshot> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CbcatFix.MOD_ID, "telemetry"));
        static final StreamCodec<FriendlyByteBuf, RadioLink.Report> ROW = StreamCodec.of((buf, row) -> {
            var frame = row.frame();
            buf.writeVarInt(row.id());
            buf.writeByte(row.channel());
            buf.writeVarInt(frame.age());
            buf.writeDouble(frame.x());
            buf.writeDouble(frame.y());
            buf.writeDouble(frame.z());
            buf.writeFloat((float) frame.pitch());
            buf.writeFloat((float) frame.yaw());
            buf.writeDouble(frame.speed());
            buf.writeDouble(row.out());
        }, buf -> {
            int id = buf.readVarInt(), channel = buf.readUnsignedByte();
            var frame = new ModuleProgram.Frame(buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(), buf.readFloat(), buf.readDouble(), true, 0, 0);
            return new RadioLink.Report(id, frame, channel, buf.readDouble());
        });
        static final StreamCodec<FriendlyByteBuf, Snapshot> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, Snapshot::pos, ROW.apply(ByteBufCodecs.list(RadioLink.MAX_ROWS)), Snapshot::rows, Snapshot::new);
        @Override public Type<Snapshot> type() { return TYPE; }

        public void applyTo(NodeGraph graph) {
            for (var node : graph.getNodes().values()) {
                if (node instanceof RocketNode receiver && RocketNode.Kind.TELEMETRY.type.equals(receiver.getType())) {
                    receiver.preview(rows);
                }
            }
        }
    }

    private static final class Client {
        static void receive(Snapshot data) {
            if (net.minecraft.client.Minecraft.getInstance().screen instanceof View view) view.cbcatfix$receive(data);
        }
    }
}
