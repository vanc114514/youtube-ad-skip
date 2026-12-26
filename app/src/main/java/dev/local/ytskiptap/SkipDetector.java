package dev.local.ytskiptap;

/** All node access, including the eventual click, happens on the UI thread. */
abstract class SkipDetector<T> {
    private static final int MAX_DEPTH = 80;
    private static final int MAX_NODES = 3000;
    private int remaining;
    private T lastClicked;
    private long nextAttempt;

    abstract int childCount(T view);
    abstract T child(T view, int index);
    abstract boolean visible(T view);
    abstract boolean enabled(T view);
    abstract boolean clickable(T view);
    abstract boolean button(T view);
    abstract boolean skipId(T view);
    abstract CharSequence text(T view);
    abstract CharSequence description(T view);
    abstract boolean onScreen(T view);
    abstract boolean compact(T view);
    abstract boolean click(T view);

    final boolean check(T root, long now) {
        remaining = MAX_NODES;
        T target = find(root, 0, null, 0, 0);
        if (target == null) {
            lastClicked = null;
            return false;
        }
        if (target == lastClicked || now < nextAttempt) return false;
        nextAttempt = now + 800;
        if (!click(target)) return false;
        lastClicked = target;
        return true;
    }

    // Limit the search for a clickable parent to two levels. Never bubble
    // through a nearer clickable view to a player or a list item underneath.
    private T find(T node, int depth, T owner, int distance, int trusted) {
        if (node == null || depth > MAX_DEPTH || --remaining < 0
                || !visible(node) || !enabled(node)) return null;
        boolean direct = clickable(node);
        if (direct) {
            owner = node;
            distance = 0;
        }
        if (skipId(node)) trusted = 3;
        if (owner != null && distance <= 2 && (trusted > 0 || direct)) {
            CharSequence desc = description(node);
            CharSequence label = trusted > 0 || button(node) ? text(node) : null;
            if ((action(desc, trusted > 0) || action(label, trusted > 0))
                    && compact(owner) && onScreen(node) && onScreen(owner)
                    && !countdown(owner, 2)) {
                return owner;
            }
        }
        for (int i = childCount(node) - 1; i >= 0 && remaining > 0; i--) {
            T found = find(child(node, i), depth + 1, owner, distance + 1, trusted - 1);
            if (found != null) return found;
        }
        return null;
    }

    // Some containers keep their final accessibility label during the countdown.
    private boolean countdown(T node, int levels) {
        if (hasDigit(description(node)) || hasDigit(text(node))) return true;
        if (levels == 0) return false;
        for (int i = 0; i < childCount(node); i++) {
            T part = child(node, i);
            if (part != null && visible(part) && onScreen(part)
                    && countdown(part, levels - 1)) return true;
        }
        return false;
    }

    private static boolean hasDigit(CharSequence value) {
        if (value == null) return false;
        for (int i = 0; i < value.length(); i++) {
            if (Character.isDigit(value.charAt(i))) return true;
        }
        return false;
    }

    private static boolean action(CharSequence value, boolean trusted) {
        if (value == null || value.length() == 0 || value.length() > 32) return false;
        String s = value.toString().trim().replace('\u00a0', ' ');
        return "跳过广告".equals(s) || "跳過廣告".equals(s) || "略過廣告".equals(s)
                || "Skip ad".equalsIgnoreCase(s) || "Skip ads".equalsIgnoreCase(s)
                || (trusted && ("跳过".equals(s) || "跳過".equals(s)
                    || "略過".equals(s) || "Skip".equalsIgnoreCase(s)));
    }
}
