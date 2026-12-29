package dev.veilreach;

/** The render path alone may arm a click. Input can only consume or invalidate it. */
final class Focus {
    // Immutable BlockPos + Block or UUID + runtime entity ID. Never keep a world alive.
    private Object key, kind;
    private long since, lastFrame;
    private boolean armed;

    void clear() { key = null; kind = null; armed = false; }

    private boolean matches(Object candidate, Object type, long now) {
        return key != null && key.equals(candidate) && kind.equals(type) && now >= lastFrame && now - lastFrame <= 500;
    }

    float frame(Object candidate, Object type, long now, int dwellMs) {
        if (!matches(candidate, type, now)) {
            key = candidate;
            kind = type;
            since = now;
        }
        lastFrame = now;
        armed = now - since >= dwellMs;
        return armed ? 1.0f : (float)(now - since) / dwellMs;
    }

    // Several frames can fall between a press and handleKeybinds. Freeze the
    // last displayed decision instead of arming or losing a pending click.
    float pending(Object candidate, Object type, long now) {
        if (armed && matches(candidate, type, now)) return 1.0f;
        clear();
        return 0;
    }

    boolean retain(Object candidate, Object type, long now) {
        if (matches(candidate, type, now)) return true;
        clear();
        return false;
    }

    // Pause a previously armed, independent use while the other button is mining.
    boolean keepArmed(Object candidate, Object type, long now) {
        if (!armed || !matches(candidate, type, now)) {
            clear();
            return false;
        }
        lastFrame = now;
        return true;
    }

    boolean consume(Object candidate, Object type, long now) {
        boolean ok = armed && matches(candidate, type, now);
        clear();
        return ok;
    }
}
