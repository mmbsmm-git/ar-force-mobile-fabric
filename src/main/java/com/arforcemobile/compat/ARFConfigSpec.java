package com.arforcemobile.compat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 极简 TOML 配置层，替代 NeoForge 的 ModConfigSpec。
 *
 * 只支持本 mod 实际使用的语法：`key = true|false` 与 `key = "text"`，以及 `#` 注释。
 * 保持与上游 `config/arforcemobile-client.toml` 同名同键，旧配置文件可直接沿用。
 * 与 ModConfigSpec 不同：读取永远返回默认值或已加载值，不会抛
 * "Cannot get config value without assigned Config object present"。
 */
public final class ARFConfigSpec {

    private static final Logger LOGGER = LoggerFactory.getLogger("arforcemobile");

    private final Map<String, Object> defaults;
    private final Map<String, String> comments;
    private final Map<String, Object> values = new LinkedHashMap<>();

    ARFConfigSpec(Map<String, Object> defaults, Map<String, String> comments) {
        this.defaults = defaults;
        this.comments = comments;
        this.values.putAll(defaults);
    }

    /** 从配置文件加载；文件不存在时生成一份带注释的默认配置。 */
    public void load(Path file) {
        try {
            if (Files.exists(file)) {
                for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                    String s = line.trim();
                    if (s.isEmpty() || s.startsWith("#") || !s.contains("=")) {
                        continue;
                    }
                    int eq = s.indexOf('=');
                    String key = s.substring(0, eq).trim();
                    String raw = s.substring(eq + 1).trim();
                    if (!defaults.containsKey(key)) {
                        continue; // 忽略未知键，保证旧配置兼容
                    }
                    Object def = defaults.get(key);
                    Object parsed = parse(raw, def);
                    if (parsed != null) {
                        values.put(key, parsed);
                    }
                }
            } else {
                writeDefaults(file);
            }
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("[ARForceMobile] config load failed, using defaults: {}", e.toString());
        }
    }

    private void writeDefaults(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        StringBuilder sb = new StringBuilder("# ar-force-mobile (Fabric port) client config\n")
                .append("# Desktop environments are never affected; all switches are mobile-only.\n\n");
        for (Map.Entry<String, Object> e : defaults.entrySet()) {
            String c = comments.get(e.getKey());
            if (c != null && !c.isEmpty()) {
                sb.append("# ").append(c.replace("\n", "\n# ")).append('\n');
            }
            Object v = e.getValue();
            sb.append(e.getKey()).append(" = ").append(v instanceof String ? "\"" + v + "\"" : v).append('\n');
        }
        Files.writeString(file, sb.toString(), StandardCharsets.UTF_8);
        LOGGER.info("[ARForceMobile] wrote default config to {}", file);
    }

    private static Object parse(String raw, Object def) {
        String v = raw;
        int hash = v.indexOf(" #");
        if (hash >= 0) {
            v = v.substring(0, hash).trim();
        }
        if (def instanceof Boolean) {
            if ("true".equalsIgnoreCase(v)) return Boolean.TRUE;
            if ("false".equalsIgnoreCase(v)) return Boolean.FALSE;
            return null;
        }
        if (v.length() >= 2 && v.startsWith("\"") && v.endsWith("\"")) {
            return v.substring(1, v.length() - 1);
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    <T> T get(String key) {
        Object v = values.get(key);
        return v == null ? (T) defaults.get(key) : (T) v;
    }

    /** 供 /arforce 等运行期覆盖调试使用（只改内存，不写盘）。 */
    <T> void set(String key, T value) {
        values.put(key, value);
    }

    public static final class Builder {
        private final Map<String, Object> defaults = new LinkedHashMap<>();
        private final Map<String, String> comments = new LinkedHashMap<>();
        private final Map<String, ARFConfigValue<?>> created = new LinkedHashMap<>();
        private String pendingComment;

        public Builder comment(String... lines) {
            pendingComment = String.join("\n", lines);
            return this;
        }

        public ARFConfigValue<Boolean> define(String key, boolean def) {
            defaults.put(key, def);
            if (pendingComment != null) comments.put(key, pendingComment);
            pendingComment = null;
            ARFConfigValue<Boolean> v = new ARFConfigValue<>(key, Boolean.class);
            created.put(key, v);
            return v;
        }

        public ARFConfigValue<String> define(String key, String def) {
            defaults.put(key, def);
            if (pendingComment != null) comments.put(key, pendingComment);
            pendingComment = null;
            ARFConfigValue<String> v = new ARFConfigValue<>(key, String.class);
            created.put(key, v);
            return v;
        }

        @SuppressWarnings("unchecked")
        public ARFConfigSpec build() {
            ARFConfigSpec spec = new ARFConfigSpec(defaults, comments);
            for (Map.Entry<String, ARFConfigValue<?>> e : created.entrySet()) {
                ((ARFConfigValue<Object>) e.getValue()).attach(spec, defaults.get(e.getKey()));
            }
            return spec;
        }
    }

    /** 与 ModConfigSpec.BooleanValue / ConfigValue 一样通过 get() 读取。 */
    public static final class ARFConfigValue<T> {
        private final String key;
        private final Class<T> type;
        private volatile ARFConfigSpec owner;
        private T fallback;

        ARFConfigValue(String key, Class<T> type) {
            this.key = key;
            this.type = type;
        }

        void attach(ARFConfigSpec spec, T def) {
            this.owner = spec;
            this.fallback = def;
        }

        public T get() {
            ARFConfigSpec s = owner;
            return s == null ? fallback : s.get(key);
        }

        public void set(T value) {
            ARFConfigSpec s = owner;
            if (s != null) s.set(key, value);
            else fallback = value;
        }

        public String key() {
            return key;
        }

        public Class<T> type() {
            return type;
        }
    }
}
