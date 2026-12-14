package dev.svcquickcall.paper;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/**
 * Byte layout of the QuickCall packets. This MUST match the Fabric payload codecs in QuickCallPayloads:
 * UUID = two big-endian longs, String = VarInt byte length + UTF-8, boolean = one byte.
 */
final class Wire {
    static final String NS = "svc-quickcall";

    // client -> server
    static final String CALL_REQUEST = NS + ":call_request";
    static final String CALL_RESPONSE = NS + ":call_response";
    static final String CALL_END = NS + ":call_end";
    static final String TOGGLE_DND = NS + ":toggle_dnd";
    static final String DIRECTORY_REQUEST = NS + ":directory_request";

    // server -> client
    static final String DIRECTORY = NS + ":directory";
    static final String INCOMING = NS + ":incoming";
    static final String CALL_STATE = NS + ":call_state";

    static final int MAX_NAME = 64;
    static final int MAX_DIRECTORY = 256;

    private Wire() {}

    // ---- reading ----
    static UUID readUuid(ByteBuffer in) {
        return new UUID(in.getLong(), in.getLong());
    }

    static boolean readBoolean(ByteBuffer in) {
        return in.get() != 0;
    }

    // ---- writing ----
    static final class Out {
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        private final DataOutputStream out = new DataOutputStream(bytes);

        Out uuid(UUID id) {
            try {
                out.writeLong(id.getMostSignificantBits());
                out.writeLong(id.getLeastSignificantBits());
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            return this;
        }

        Out bool(boolean value) {
            try {
                out.writeBoolean(value);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            return this;
        }

        Out varInt(int value) {
            try {
                while ((value & -128) != 0) {
                    out.writeByte(value & 127 | 128);
                    value >>>= 7;
                }
                out.writeByte(value);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            return this;
        }

        Out string(String value) {
            byte[] data = value.getBytes(StandardCharsets.UTF_8);
            if (data.length > MAX_NAME * 3) { // vanilla limit is maxLength * 3 bytes
                data = java.util.Arrays.copyOf(data, MAX_NAME * 3);
            }
            varInt(data.length);
            try {
                out.write(data);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            return this;
        }

        byte[] toBytes() {
            return bytes.toByteArray();
        }
    }

    record Entry(UUID uuid, String name) {}

    static byte[] directory(List<Entry> players) {
        int count = Math.min(players.size(), MAX_DIRECTORY);
        Out out = new Out().varInt(count);
        for (Entry e : players.subList(0, count)) out.uuid(e.uuid()).string(e.name());
        return out.toBytes();
    }

    static byte[] incoming(UUID caller, String callerName) {
        return new Out().uuid(caller).string(callerName).toBytes();
    }

    static byte[] callState(boolean active, String otherName) {
        return new Out().bool(active).string(otherName).toBytes();
    }
}
