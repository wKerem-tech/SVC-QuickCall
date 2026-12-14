package dev.svcquickcall.network;

import dev.svcquickcall.QuickCallMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.network.packet.CustomPayload.Id;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class QuickCallPayloads {
    private QuickCallPayloads() {}

    private static <T extends CustomPayload> Id<T> id(String path) {
        return new Id<>(Identifier.of(QuickCallMod.MOD_ID, path));
    }

    public record CallRequest(UUID target) implements CustomPayload {
        public static final Id<CallRequest> ID = id("call_request");
        public static final PacketCodec<RegistryByteBuf, CallRequest> CODEC = PacketCodec.of(
                (value, buf) -> buf.writeUuid(value.target),
                buf -> new CallRequest(buf.readUuid()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record CallResponse(UUID caller, boolean accepted) implements CustomPayload {
        public static final Id<CallResponse> ID = id("call_response");
        public static final PacketCodec<RegistryByteBuf, CallResponse> CODEC = PacketCodec.of(
                (value, buf) -> { buf.writeUuid(value.caller); buf.writeBoolean(value.accepted); },
                buf -> new CallResponse(buf.readUuid(), buf.readBoolean()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record CallEnd() implements CustomPayload {
        public static final Id<CallEnd> ID = id("call_end");
        public static final PacketCodec<RegistryByteBuf, CallEnd> CODEC = PacketCodec.unit(new CallEnd());
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record ToggleDnd(boolean enabled) implements CustomPayload {
        public static final Id<ToggleDnd> ID = id("toggle_dnd");
        public static final PacketCodec<RegistryByteBuf, ToggleDnd> CODEC = PacketCodec.of(
                (value, buf) -> buf.writeBoolean(value.enabled),
                buf -> new ToggleDnd(buf.readBoolean()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Client asks the server for a fresh list of callable players (sent when the picker opens). */
    public record DirectoryRequest() implements CustomPayload {
        public static final Id<DirectoryRequest> ID = id("directory_request");
        public static final PacketCodec<RegistryByteBuf, DirectoryRequest> CODEC = PacketCodec.unit(new DirectoryRequest());
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record DirectoryEntry(UUID uuid, String name) {}
    public record Directory(List<DirectoryEntry> players) implements CustomPayload {
        public static final Id<Directory> ID = id("directory");
        public static final PacketCodec<RegistryByteBuf, Directory> CODEC = PacketCodec.of(
                (value, buf) -> {
                    int count = Math.min(value.players.size(), 256);
                    buf.writeVarInt(count);
                    for (DirectoryEntry entry : value.players.subList(0, count)) {
                        buf.writeUuid(entry.uuid());
                        buf.writeString(entry.name(), 64);
                    }
                },
                buf -> {
                    int size = Math.min(buf.readVarInt(), 256);
                    List<DirectoryEntry> entries = new ArrayList<>(size);
                    for (int i = 0; i < size; i++) entries.add(new DirectoryEntry(buf.readUuid(), buf.readString(64)));
                    return new Directory(entries);
                });
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record Incoming(UUID caller, String callerName) implements CustomPayload {
        public static final Id<Incoming> ID = id("incoming");
        public static final PacketCodec<RegistryByteBuf, Incoming> CODEC = PacketCodec.of(
                (value, buf) -> { buf.writeUuid(value.caller); buf.writeString(value.callerName, 64); },
                buf -> new Incoming(buf.readUuid(), buf.readString(64)));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record CallState(boolean active, String otherName) implements CustomPayload {
        public static final Id<CallState> ID = id("call_state");
        public static final PacketCodec<RegistryByteBuf, CallState> CODEC = PacketCodec.of(
                (value, buf) -> { buf.writeBoolean(value.active); buf.writeString(value.otherName, 64); },
                buf -> new CallState(buf.readBoolean(), buf.readString(64)));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
}
