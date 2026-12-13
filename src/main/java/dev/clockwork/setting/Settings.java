package dev.clockwork.setting;

import com.google.gson.JsonObject;
import java.util.List;

/** Typed settings shared by modules and rendered by the ClickGUI. */
public final class Settings {
    private Settings() {}

    public abstract static class Setting<T> {
        public final String name;
        public T value;

        protected Setting(String name, T value) {
            this.name = name;
            this.value = value;
        }

        public abstract void save(JsonObject object);
        public abstract void load(JsonObject object);
    }

    public static class Bool extends Setting<Boolean> {
        public Bool(String name, boolean value) { super(name, value); }
        public boolean on() { return value; }
        public void save(JsonObject object) { object.addProperty(name, value); }
        public void load(JsonObject object) {
            if (object.has(name) && object.get(name).isJsonPrimitive())
                value = object.get(name).getAsBoolean();
        }
    }

    public static class Num extends Setting<Double> {
        public final double min, max, step;

        public Num(String name, double value, double min, double max, double step) {
            super(name, value);
            this.min = min;
            this.max = max;
            this.step = step;
            set(value);
        }

        public double get() { return value; }
        public float f() { return value.floatValue(); }
        public int i() { return (int) Math.round(value); }

        public void set(double input) {
            double bounded = Math.max(min, Math.min(max, input));
            if (step > 0.0) {
                double steps = Math.round((bounded - min) / step);
                bounded = min + steps * step;
            }
            value = Math.max(min, Math.min(max, bounded));
        }

        public void save(JsonObject object) { object.addProperty(name, value); }
        public void load(JsonObject object) {
            if (object.has(name) && object.get(name).isJsonPrimitive()) {
                try { set(object.get(name).getAsDouble()); } catch (RuntimeException ignored) {}
            }
        }
    }

    public static class Mode extends Setting<String> {
        public final List<String> modes;

        public Mode(String name, String... modes) {
            super(name, modes.length == 0 ? "" : modes[0]);
            this.modes = List.of(modes);
        }

        public boolean is(String mode) { return value.equals(mode); }

        public void cycle(int direction) {
            if (modes.isEmpty()) return;
            int index = modes.indexOf(value);
            if (index < 0) index = 0;
            value = modes.get(Math.floorMod(index + direction, modes.size()));
        }

        public void save(JsonObject object) { object.addProperty(name, value); }
        public void load(JsonObject object) {
            if (object.has(name) && object.get(name).isJsonPrimitive()) {
                String candidate = object.get(name).getAsString();
                if (modes.contains(candidate)) value = candidate;
            }
        }
    }

    /** Hue, saturation, brightness and opacity, with an optional animated hue. */
    public static class Color extends Setting<Float> {
        public float sat = 0.85f;
        public float bri = 1.0f;
        public float alpha = 0.9f;
        public boolean rainbow;

        public Color(String name, float hue, float alpha) {
            super(name, clamp(hue));
            this.alpha = clamp(alpha);
        }

        public int rgb() {
            float hue = rainbow ? (System.currentTimeMillis() % 6000L) / 6000.0f : value;
            return java.awt.Color.HSBtoRGB(hue, clamp(sat), clamp(bri)) & 0xFFFFFF;
        }

        public int argb() {
            return (Math.round(clamp(alpha) * 255.0f) << 24) | rgb();
        }

        public float r() { return ((rgb() >> 16) & 255) / 255.0f; }
        public float g() { return ((rgb() >> 8) & 255) / 255.0f; }
        public float b() { return (rgb() & 255) / 255.0f; }

        public void save(JsonObject object) {
            JsonObject color = new JsonObject();
            color.addProperty("h", value);
            color.addProperty("s", sat);
            color.addProperty("b", bri);
            color.addProperty("a", alpha);
            color.addProperty("rainbow", rainbow);
            object.add(name, color);
        }

        public void load(JsonObject object) {
            if (!object.has(name) || !object.get(name).isJsonObject()) return;
            JsonObject color = object.getAsJsonObject(name);
            value = readFloat(color, "h", value);
            sat = clamp(readFloat(color, "s", sat));
            bri = clamp(readFloat(color, "b", bri));
            alpha = clamp(readFloat(color, "a", alpha));
            if (color.has("rainbow") && color.get("rainbow").isJsonPrimitive()) {
                try { rainbow = color.get("rainbow").getAsBoolean(); } catch (RuntimeException ignored) {}
            }
        }

        private static float readFloat(JsonObject object, String key, float fallback) {
            if (!object.has(key) || !object.get(key).isJsonPrimitive()) return fallback;
            try { return object.get(key).getAsFloat(); } catch (RuntimeException ignored) { return fallback; }
        }

        private static float clamp(float value) {
            if (!Float.isFinite(value)) return 0.0f;
            return Math.max(0.0f, Math.min(1.0f, value));
        }
    }
}
