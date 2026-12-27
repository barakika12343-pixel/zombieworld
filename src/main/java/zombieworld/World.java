package zombieworld;

import java.util.Random;

/** Страны и города вычисляются из сида мира, поэтому всегда стоят на тех же местах. */
public final class World {
    public static final int CELL = 320, COUNTRY = 1280;
    private static final String[] A = {"Нор", "Вест", "Аль", "Кра", "Зар", "Бел", "Тор", "Эль"};
    private static final String[] B = {"до", "ви", "ме", "но", "ра", "ли"};
    private static final String[] C = {"ния", "ландия", "стан", "рия"};

    public record City(int x, int z, int radius) {
        public boolean contains(int px, int pz) {
            long dx = px - x, dz = pz - z;
            return dx * dx + dz * dz <= (long) radius * radius;
        }
    }

    public static Random random(long seed, int x, int z, int salt) {
        return new Random(seed ^ (x * 341873128712L) ^ (z * 132897987541L) ^ (salt * 7919L));
    }

    public static City cityInCell(long seed, int gx, int gz) {
        Random r = random(seed, gx, gz, 1);
        if (r.nextFloat() > 0.6f) return null;
        return new City(gx * CELL + 96 + r.nextInt(128), gz * CELL + 96 + r.nextInt(128), 48 + r.nextInt(49));
    }

    public static City cityAt(long seed, int x, int z) {
        City c = cityInCell(seed, Math.floorDiv(x, CELL), Math.floorDiv(z, CELL));
        return c != null && c.contains(x, z) ? c : null;
    }

    public static int style(long seed, int x, int z) {
        return random(seed, Math.floorDiv(x, COUNTRY), Math.floorDiv(z, COUNTRY), 2).nextInt(4);
    }

    public static String country(long seed, int x, int z) {
        Random r = random(seed, Math.floorDiv(x, COUNTRY), Math.floorDiv(z, COUNTRY), 3);
        return A[r.nextInt(A.length)] + B[r.nextInt(B.length)] + C[r.nextInt(C.length)];
    }
}
