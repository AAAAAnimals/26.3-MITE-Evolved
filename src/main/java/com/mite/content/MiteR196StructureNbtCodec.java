package com.mite.content;

import java.io.BufferedInputStream;
import java.io.DataInput;
import java.io.DataInputStream;
import java.io.DataOutput;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * R196 structure saved-data boundary: ci/cl/by/cg and scalar tags bx..ck, ce.
 * Positive disk IDs are 128-id; this is deliberately not the host NbtIo format.
 * Only ordinary data IO is implemented; original forced-exit/compatibility checks are excluded.
 */
public final class MiteR196StructureNbtCodec {
    private MiteR196StructureNbtCodec() { }

    /** ci requires a named compound; its actual name survives an explicit codec round trip. */
    public record NamedCompound(String name, MiteStructureTag value) {
        public NamedCompound { if (name == null) name = ""; }
    }

    private enum End { INSTANCE }
    private record NamedTag(int type, String name, Object value) { }

    /** cl:69-78 wraps only payload IOException, leaving headers and runtime failures distinct. */
    private static final class NbtReadException extends RuntimeException {
        private final String tagName;
        private final int tagType;
        private NbtReadException(String name, int type, IOException cause) {
            super("Loading NBT data: tag name=" + name + ", tag type=" + type, cause);
            this.tagName = name;
            this.tagType = type;
        }
        public String tagName() { return this.tagName; }
        public int tagType() { return this.tagType; }
    }

    /** ci:18-25. Finally-close intentionally has ordinary finally exception precedence. */
    public static NamedCompound readCompressed(InputStream input) throws IOException {
        DataInputStream data = new DataInputStream(new BufferedInputStream(new GZIPInputStream(input)));
        try { return read(data); }
        finally { data.close(); }
    }

    /** ci:28-35: no extra output buffer, temporary file or host-format fallback. */
    public static void writeCompressed(NamedCompound root, OutputStream output) throws IOException {
        DataOutputStream data = new DataOutputStream(new GZIPOutputStream(output));
        try { write(root, data); }
        finally { data.close(); }
    }

    public static NamedCompound read(DataInput input) throws IOException {
        NamedTag root = readNamed(input, 0);
        if (root.value() instanceof MiteStructureTag compound) return new NamedCompound(root.name(), compound);
        throw new IOException("Root tag must be a named compound tag"); // ci:103-109
    }

    public static void write(NamedCompound root, DataOutput output) throws IOException {
        // Derive the type before writing, so a null root payload is not silently written as a compound.
        writeNamed(new NamedTag(typeOf(root.value()), root.name(), root.value()), output);
    }

    private static int diskId(int id) { return (byte) (id > 0 ? 128 - id : id); }

    private static NamedTag readNamed(DataInput input, int depth) throws IOException {
        int type = diskId(input.readByte());
        if (type == 0) return new NamedTag(0, "", End.INSTANCE);
        String name = input.readUTF(); // Header failures stay IOException, outside cl's payload catch.
        try { return new NamedTag(type, name, readPayload(type, input, depth)); }
        catch (IOException failure) { throw new NbtReadException(name, type, failure); }
    }

    private static Object readPayload(int type, DataInput input, int depth) throws IOException {
        return switch (type) {
            case 0 -> End.INSTANCE; // cc:11-16: zero bytes, including a list of END values.
            case 1 -> input.readByte();
            case 2 -> input.readShort();
            case 3 -> input.readInt();
            case 4 -> input.readLong();
            case 5 -> input.readFloat();
            case 6 -> input.readDouble();
            case 7 -> {
                byte[] bytes = new byte[input.readInt()]; // bw:26-28 retains negative-size failure.
                input.readFully(bytes);
                yield bytes;
            }
            case 8 -> input.readUTF();
            case 9 -> {
                checkDepth(depth);
                int elementType = diskId(input.readByte());
                int count = input.readInt();
                List<Object> list = new ArrayList<>(); // cg:44: do not reject negative list length.
                for (int i = 0; i < count; i++) list.add(readPayload(elementType, input, depth + 1));
                yield list;
            }
            case 10 -> {
                checkDepth(depth);
                MiteStructureTag compound = new MiteStructureTag();
                NamedTag child;
                while ((child = readNamed(input, depth + 1)).type() != 0) {
                    compound.rawValues().put(child.name(), child.value());
                }
                yield compound;
            }
            case 11 -> {
                int[] integers = new int[input.readInt()]; // ce:29-33: no negative-length coercion.
                for (int i = 0; i < integers.length; i++) integers[i] = input.readInt();
                yield integers;
            }
            // cl's unsupported factory result is null; no modern TAG_Long_Array or numeric fallback.
            default -> throw new NullPointerException("Unsupported R196 NBT tag type " + type);
        };
    }

    private static void checkDepth(int depth) {
        if (depth > 512) throw new RuntimeException("Tried to read NBT tag with too high complexity, depth > 512");
    }

    private static void writeNamed(NamedTag tag, DataOutput output) throws IOException {
        output.writeByte(diskId(tag.type()));
        if (tag.type() != 0) {
            output.writeUTF(tag.name() == null ? "" : tag.name());
            writePayload(tag.type(), tag.value(), output);
        }
    }

    private static int typeOf(Object value) {
        if (value == End.INSTANCE) return 0;
        if (value instanceof Byte || value instanceof Boolean) return 1;
        if (value instanceof Short) return 2;
        if (value instanceof Integer) return 3;
        if (value instanceof Long) return 4;
        if (value instanceof Float) return 5;
        if (value instanceof Double) return 6;
        if (value instanceof byte[]) return 7;
        if (value instanceof String) return 8;
        if (value instanceof List<?>) return 9;
        if (value instanceof MiteStructureTag) return 10;
        if (value instanceof int[]) return 11;
        if (value == null) throw new NullPointerException("Null R196 NBT value");
        throw new IllegalArgumentException("Unsupported R196 NBT value: " + value.getClass().getName());
    }

    private static void writePayload(int type, Object value, DataOutput output) throws IOException {
        switch (type) {
            case 0 -> { }
            case 1 -> output.writeByte(value instanceof Boolean flag ? (flag ? 1 : 0) : (Byte) value);
            case 2 -> output.writeShort((Short) value);
            case 3 -> output.writeInt((Integer) value);
            case 4 -> output.writeLong((Long) value);
            case 5 -> output.writeFloat((Float) value);
            case 6 -> output.writeDouble((Double) value);
            case 7 -> {
                byte[] bytes = (byte[]) value;
                output.writeInt(bytes.length);
                output.write(bytes);
            }
            case 8 -> output.writeUTF((String) value);
            case 9 -> {
                List<?> list = (List<?>) value;
                output.writeByte(diskId(list.isEmpty() ? 1 : typeOf(list.get(0)))); // cg:20-28
                output.writeInt(list.size());
                // cg writes every actual child's payload; it adds no homogeneity validation.
                for (Object element : list) writePayload(typeOf(element), element, output);
            }
            case 10 -> {
                for (Map.Entry<String, Object> entry : ((MiteStructureTag) value).rawValues().entrySet()) {
                    writeNamed(new NamedTag(typeOf(entry.getValue()), entry.getKey(), entry.getValue()), output);
                }
                output.writeByte(0);
            }
            case 11 -> {
                int[] integers = (int[]) value;
                output.writeInt(integers.length);
                for (int integer : integers) output.writeInt(integer);
            }
            default -> throw new NullPointerException("Unsupported R196 NBT tag type " + type);
        }
    }
}
