package com.iafenvoy.stellar.data.stars;

import com.iafenvoy.stellar.Stellar;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.lang.foreign.Arena;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.PriorityQueue;
import java.util.stream.Stream;

public final class StarCatalog {
    private static final int MAX_STARS = 32000;
    private static final int MAGIC = 0x835f040a;
    private static final int HEADER_SIZE = 28;
    private static final float EPOCH_JD = 2457389f;
    private static final double MAS_TO_RAD = Math.PI / 648000000;
    private static final Comparator<Star> BY_MAGNITUDE = Comparator.comparingInt(Star::magnitudeMillis);

    private StarCatalog() {
    }

    // At observer phase zero, catalog +X is zenith, +Y is east, and +Z is north.
    public record Star(float x, float y, float z, int magnitudeMillis, float colorIndex, int hip, int component,
                       long gaia, double parallaxMas) {
        public double magnitude() {
            return this.magnitudeMillis / 1000.0;
        }
    }

    public static List<Star> load(Path directory) {
        PriorityQueue<Star> brightest = new PriorityQueue<>(BY_MAGNITUDE.reversed());
        try (Stream<@NotNull Path> entries = Files.list(directory)) {
            for (Path file : entries.filter(Files::isRegularFile).filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".cat")).sorted().toList()) {
                try {
                    read(file, brightest);
                } catch (IOException | RuntimeException e) {
                    Stellar.LOGGER.warn("Skipping star catalog {}: {}", file, e.getMessage());
                }
            }
        } catch (IOException e) {
            Stellar.LOGGER.warn("Cannot list star catalogs in {}", directory, e);
        }
        Stellar.LOGGER.info("Loaded {} catalog stars from {}", brightest.size(), directory);
        return brightest.stream().sorted(BY_MAGNITUDE).toList();
    }

    private static void read(Path file, PriorityQueue<Star> brightest) throws IOException {
        try (FileChannel channel = FileChannel.open(file); Arena arena = Arena.ofConfined()) {
            long size = channel.size();
            if (size < HEADER_SIZE || size > Integer.MAX_VALUE) throw new IOException("Unsupported file size");
            ByteBuffer data = channel.map(FileChannel.MapMode.READ_ONLY, 0, size, arena).asByteBuffer().order(ByteOrder.LITTLE_ENDIAN);
            if (data.getInt(0) == Integer.reverseBytes(MAGIC)) data.order(ByteOrder.BIG_ENDIAN);
            if (data.getInt(0) != MAGIC || data.getInt(8) != 0 || data.getFloat(24) != EPOCH_JD)
                throw new IOException("Unsupported Stellarium catalog version or epoch");
            int type = data.getInt(4);
            int level = data.getInt(16);
            int stride = switch (type) {
                case 0 -> 48;
                case 1 -> 32;
                case 2 -> 16;
                default -> throw new IOException("Unknown star record type " + type);
            };
            if (level < 0 || level > 8) throw new IOException("Invalid catalog level " + level);
            int zones = (20 << (2 * level)) + 1;
            int records = HEADER_SIZE + 4 * zones;
            if (records > size) throw new IOException("Truncated zone table");
            long total = 0;
            for (int offset = HEADER_SIZE; offset < records; offset += 4)
                total += Integer.toUnsignedLong(data.getInt(offset));
            if (records + total * stride != size) throw new IOException("Record count does not match file length");

            // Recent catalogs use little-endian record fields regardless of header byte order.
            data.order(ByteOrder.LITTLE_ENDIAN);
            for (int offset = records; offset < size; offset += stride) {
                int magnitude = switch (type) {
                    case 0 -> data.getShort(offset + 34);
                    case 1 -> data.getShort(offset + 26);
                    default -> 16000 + 20 * Byte.toUnsignedInt(data.get(offset + 15));
                };
                if (brightest.size() == MAX_STARS && magnitude >= brightest.element().magnitudeMillis()) continue;
                Star star = decode(data, offset, type, magnitude);
                if (star == null) continue;
                if (brightest.size() == MAX_STARS) brightest.remove();
                brightest.add(star);
            }
        }
    }

    private static Star decode(ByteBuffer data, int offset, int type, int magnitude) {
        long gaia = data.getLong(offset);
        if (type == 0) {
            double x = data.getInt(offset + 8), y = data.getInt(offset + 12), z = data.getInt(offset + 16);
            double length = Math.sqrt(x * x + y * y + z * z);
            if (Math.abs(length - 2e9) > 2e6) return null;
            int hip = uint24(data, offset + 45);
            return new Star((float) (y / length), (float) (x / length), (float) (-z / length), magnitude, data.getShort(offset + 32) / 1000f, hip >>> 5, hip & 31, gaia, Short.toUnsignedInt(data.getShort(offset + 36)) * .02);
        }
        double ra, dec, parallax;
        float color;
        if (type == 1) {
            ra = data.getInt(offset + 8) * MAS_TO_RAD;
            dec = data.getInt(offset + 12) * MAS_TO_RAD;
            color = data.getShort(offset + 24) / 1000f;
            parallax = Short.toUnsignedInt(data.getShort(offset + 28)) * .01;
        } else {
            ra = uint24(data, offset + 8) * 100 * MAS_TO_RAD;
            dec = (uint24(data, offset + 11) - 3240000) * 100 * MAS_TO_RAD;
            color = Byte.toUnsignedInt(data.get(offset + 14)) * .025f - 1;
            parallax = 0;
        }
        if (Math.abs(dec) > Math.PI / 2 || ra < 0 || ra > Math.TAU) return null;
        double cosDec = Math.cos(dec);
        return new Star((float) (cosDec * Math.sin(ra)), (float) (cosDec * Math.cos(ra)), (float) -Math.sin(dec), magnitude, color, 0, 0, gaia, parallax);
    }

    private static int uint24(ByteBuffer data, int offset) {
        return Byte.toUnsignedInt(data.get(offset)) | Byte.toUnsignedInt(data.get(offset + 1)) << 8 | Byte.toUnsignedInt(data.get(offset + 2)) << 16;
    }
}
