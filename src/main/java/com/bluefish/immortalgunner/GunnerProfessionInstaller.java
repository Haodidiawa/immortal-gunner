package com.bluefish.immortalgunner;

/**
 * PoC-1：把一个 GUNNER（枪手）常量塞进《永生》的 Profession 枚举。
 *
 * 关键点（都是实测出来的）：
 *  - JDK 17 禁止反射构造枚举（IllegalArgumentException: Cannot reflectively create enum objects），
 *    所以只能用 sun.misc.Unsafe.allocateInstance 绕过构造器；
 *  - Enum 的 name / ordinal 是 java.lang.Enum 里的 final 字段，profession 自己的 title/icon/color 也是 final，
 *    统统用 Unsafe 的 objectFieldOffset + putXxx 写；
 *  - 枚举的 $VALUES 是 private static final 数组，换成新数组必须用
 *    staticFieldBase + staticFieldOffset + putObject(base, offset, ...)，传 null 会直接 ACCESS_VIOLATION 崩 JVM（已踩过）；
 *  - Class.enumConstants / enumConstantDirectory 是 Enum.valueOf 的缓存，顺手清掉，valueOf("GUNNER") 才能用。
 */
public final class GunnerProfessionInstaller {

    public static final String TARGET_CLASS = "com.tearhpi.immortal.profession.Profession";
    public static final String CONSTANT_NAME = "GUNNER";
    public static final String TITLE = "烈焰狙击手";
    public static final String ICON = "gunner";
    public static final int COLOR = 0xFFB36B2A;

    private static volatile boolean attempted;
    private static volatile Object constant;
    private static volatile int ordinal = -1;

    private GunnerProfessionInstaller() {
    }

    public static synchronized void install() {
        if (constant != null) {
            return;
        }
        if (attempted) {
            return;
        }
        attempted = true;

        try {
            Class<?> type = Class.forName(TARGET_CLASS, true, GunnerProfessionInstaller.class.getClassLoader());
            Object[] values = (Object[]) type.getMethod("values").invoke(null);

            // 已经装过（例如另一个入口先跑了）就别重复
            for (Object value : values) {
                if (value != null && CONSTANT_NAME.equals(((Enum<?>) value).name())) {
                    constant = value;
                    ordinal = ((Enum<?>) value).ordinal();
                    log("already present, ordinal=" + ordinal);
                    return;
                }
            }

            Class<?> unsafeType = Class.forName("sun.misc.Unsafe");
            java.lang.reflect.Field theUnsafe = unsafeType.getDeclaredField("theUnsafe");
            theUnsafe.setAccessible(true);
            Object unsafe = theUnsafe.get(null);

            java.lang.reflect.Method allocateInstance = unsafeType.getMethod("allocateInstance", Class.class);
            java.lang.reflect.Method objectFieldOffset = unsafeType.getMethod("objectFieldOffset", java.lang.reflect.Field.class);
            java.lang.reflect.Method staticFieldBase = unsafeType.getMethod("staticFieldBase", java.lang.reflect.Field.class);
            java.lang.reflect.Method staticFieldOffset = unsafeType.getMethod("staticFieldOffset", java.lang.reflect.Field.class);
            java.lang.reflect.Method putObject = unsafeType.getMethod("putObject", Object.class, long.class, Object.class);
            java.lang.reflect.Method putInt = unsafeType.getMethod("putInt", Object.class, long.class, int.class);

            int nextOrdinal = values.length;

            // 1) 绕过构造器造实例
            Object gunner = allocateInstance.invoke(unsafe, type);

            // 2) Enum.name / Enum.ordinal
            java.lang.reflect.Field nameField = Enum.class.getDeclaredField("name");
            java.lang.reflect.Field ordinalField = Enum.class.getDeclaredField("ordinal");
            putObject.invoke(unsafe, gunner, (long) objectFieldOffset.invoke(unsafe, nameField), CONSTANT_NAME);
            putInt.invoke(unsafe, gunner, (long) objectFieldOffset.invoke(unsafe, ordinalField), nextOrdinal);

            // 3) Profession.title / icon / color
            putObject.invoke(unsafe, gunner, (long) objectFieldOffset.invoke(unsafe, type.getDeclaredField("title")), TITLE);
            putObject.invoke(unsafe, gunner, (long) objectFieldOffset.invoke(unsafe, type.getDeclaredField("icon")), ICON);
            putInt.invoke(unsafe, gunner, (long) objectFieldOffset.invoke(unsafe, type.getDeclaredField("color")), COLOR);

            // 4) 换掉 $VALUES
            java.lang.reflect.Field valuesField = type.getDeclaredField("$VALUES");
            valuesField.setAccessible(true);
            Object[] next = java.util.Arrays.copyOf(values, values.length + 1);
            next[nextOrdinal] = gunner;
            Object base = staticFieldBase.invoke(unsafe, valuesField);
            long offset = (long) staticFieldOffset.invoke(unsafe, valuesField);
            putObject.invoke(unsafe, base, offset, next);

            // 5) 清 Enum.valueOf 的缓存（best-effort）
            try {
                java.lang.reflect.Field enumConstants = Class.class.getDeclaredField("enumConstants");
                java.lang.reflect.Field enumConstantDirectory = Class.class.getDeclaredField("enumConstantDirectory");
                putObject.invoke(unsafe, type, (long) objectFieldOffset.invoke(unsafe, enumConstants), next);
                putObject.invoke(unsafe, type, (long) objectFieldOffset.invoke(unsafe, enumConstantDirectory), null);
            } catch (Throwable ignored) {
                log("enum cache patch skipped: " + ignored);
            }

            constant = gunner;
            ordinal = nextOrdinal;
            log("injected " + CONSTANT_NAME + " at ordinal " + nextOrdinal + ", values=" + (((Object[]) type.getMethod("values").invoke(null)).length));
        } catch (Throwable t) {
            log("INSTALL FAILED: " + t);
            t.printStackTrace();
        }
    }

    public static boolean isGunner(Enum<?> value) {
        return value != null && CONSTANT_NAME.equals(value.name());
    }

    public static String coreText(boolean upgraded) {
        return "枪手移动速度+20%，防御+500；开局携带Kar98K与全类型弹药箱。枪械直击按近战命中结算并继承通用近战增伤。擦伤弹基础范围4格。生命低于50%时自动触发保命，冷却60秒：回复20%最大生命并获得3秒移速+100%。";
    }

    private static void log(String message) {
        System.out.println("[immortal-gunner] " + message);
    }
}
