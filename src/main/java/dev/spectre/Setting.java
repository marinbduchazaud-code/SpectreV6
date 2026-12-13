package dev.spectre;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** A module option shown in the ClickGUI. Values live either in an existing Config field or in Config.extra. */
public abstract class Setting {
    public final String name;

    protected Setting(String name) {
        this.name = name;
    }

    public static final class Bool extends Setting {
        private final BooleanSupplier get;
        private final Consumer<Boolean> set;

        public Bool(String name, BooleanSupplier get, Consumer<Boolean> set) {
            super(name);
            this.get = get;
            this.set = set;
        }

        public boolean get() {
            return get.getAsBoolean();
        }

        public void toggle() {
            set.accept(!get());
        }
    }

    public static final class Num extends Setting {
        public final double min, max, step;
        private final DoubleSupplier get;
        private final DoubleConsumer set;

        public Num(String name, double min, double max, double step, DoubleSupplier get, DoubleConsumer set) {
            super(name);
            this.min = min;
            this.max = max;
            this.step = step;
            this.get = get;
            this.set = set;
        }

        public double get() {
            return get.getAsDouble();
        }

        public void set(double v) {
            v = Math.max(min, Math.min(max, v));
            v = Math.round(v / step) * step;
            set.accept(v);
        }

        public String text() {
            double v = get();
            return step >= 1 ? Long.toString(Math.round(v)) : String.format("%.2f", v);
        }
    }

    public static final class Mode extends Setting {
        public final String[] options;
        private final IntSupplier get;
        private final IntConsumer set;

        public Mode(String name, String[] options, IntSupplier get, IntConsumer set) {
            super(name);
            this.options = options;
            this.get = get;
            this.set = set;
        }

        public int get() {
            return Math.max(0, Math.min(options.length - 1, get.getAsInt()));
        }

        public void cycle(int dir) {
            int n = options.length;
            set.accept(((get() + dir) % n + n) % n);
        }

        public String current() {
            return options[get()];
        }
    }

    public static Bool extraBool(String key, String name, boolean def) {
        return new Bool(name, () -> Config.extra.getOrDefault(key, def ? 1.0 : 0.0) != 0.0,
                v -> Config.extra.put(key, v ? 1.0 : 0.0));
    }

    public static Num extraNum(String key, String name, double def, double min, double max, double step) {
        return new Num(name, min, max, step, () -> Config.extra.getOrDefault(key, def), v -> Config.extra.put(key, v));
    }

    public static Mode extraMode(String key, String name, int def, String... options) {
        return new Mode(name, options, () -> (int) Math.round(Config.extra.getOrDefault(key, (double) def)),
                v -> Config.extra.put(key, (double) v));
    }
}
