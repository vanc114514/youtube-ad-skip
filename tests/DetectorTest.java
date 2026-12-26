package dev.local.ytskiptap;

public final class DetectorTest extends SkipDetector<DetectorTest.Node> {
    static final class Node {
        Node[] children = {};
        String text, desc;
        boolean enabled = true, shown = true, compact = true, handled = true;
        boolean clickable, button, skipId;
        int clicks;

        Node(String text, Node... children) { this.text = text; this.children = children; }
        Node known() { skipId = true; return this; }
        Node clickable() { clickable = true; return this; }
        Node button() { button = true; return clickable(); }
        Node described(String s) { desc = s; return this; }
    }

    int childCount(Node n) { return n.children.length; }
    Node child(Node n, int i) { return n.children[i]; }
    boolean visible(Node n) { return n.shown; }
    boolean enabled(Node n) { return n.enabled; }
    boolean clickable(Node n) { return n.clickable; }
    boolean button(Node n) { return n.button; }
    boolean skipId(Node n) { return n.skipId; }
    CharSequence text(Node n) { return n.text; }
    CharSequence description(Node n) { return n.desc; }
    boolean onScreen(Node n) { return n.shown; }
    boolean compact(Node n) { return n.compact; }
    boolean click(Node n) { n.clicks++; return n.handled; }

    private static int count;
    static void expect(boolean result, String name) {
        if (!result) throw new AssertionError(name);
        count++;
    }

    static void noClick(Node n, String name) {
        expect(!new DetectorTest().check(n, 0) && n.clicks == 0, name);
    }

    public static void main(String[] args) {
        DetectorTest detector = new DetectorTest();
        Node label = new Node("5").known();
        Node parent = new Node(null, label).clickable();
        expect(!detector.check(parent, 0), "countdown");
        label.text = "跳过";
        parent.enabled = false;
        expect(!detector.check(parent, 100), "disabled parent");
        parent.enabled = true;
        expect(detector.check(parent, 200) && parent.clicks == 1, "enabled");
        expect(!detector.check(parent, 2000) && parent.clicks == 1, "still visible");
        label.shown = false;
        expect(!detector.check(parent, 2100), "clipped label");
        label.shown = true;
        expect(detector.check(parent, 2200) && parent.clicks == 2, "second ad");
        for (String s : new String[]{"Skip", "跳过", "跳過", "略過"}) {
            noClick(new Node(s).button(), "generic " + s);
            expect(new DetectorTest().check(new Node(s).clickable().known(), 0), "known " + s);
        }
        for (String s : new String[]{"Skip ad", "SKIP ADS", "跳过广告", "跳過廣告", "略過廣告"}) {
            expect(new DetectorTest().check(new Node(s).button(), 0), "button " + s);
            expect(new DetectorTest().check(new Node(null).clickable().described(s), 0), "description " + s);
            noClick(new Node(s).clickable(), "ordinary title " + s);
        }
        for (String s : new String[]{"Skip intro", "Skip in 5", "跳过片头", "下一条", "广告",
                "5 秒后跳过广告", "Skip ads now", "Next", "Skip survey", "", null}) {
            noClick(new Node(s).button().known(), "unrelated " + s);
        }
        noClick(new Node("Skip ad").button().described("Skip in 5"), "conflicting countdown");
        Node timer = new Node("４");
        Node container = new Node(null, timer, label).clickable().described("Skip ad");
        noClick(container, "separate countdown inside skip button");
        timer.enabled = false;
        noClick(container, "non-interactive countdown");
        timer.shown = false;
        expect(new DetectorTest().check(container, 0), "countdown disappeared");
        noClick(new Node(null).known().clickable(), "empty container");
        noClick(new Node("Skip").known(), "no owner");
        noClick(new Node(null, new Node(null, new Node(null, label))).clickable(), "too far");
        Node player = new Node(null, label).clickable();
        player.compact = false;
        noClick(player, "large player");
        Node nested = new Node(null, new Node(null, new Node("Skip"))).clickable().known();
        expect(new DetectorTest().check(nested, 0) && nested.clicks == 1, "known container");
        Node disabled = new Node("跳过").known().button();
        disabled.enabled = false;
        noClick(new Node(null, disabled).clickable(), "disabled child");
        Node retry = new Node("Skip ad").button();
        retry.handled = false;
        detector = new DetectorTest();
        expect(!detector.check(retry, 0), "failed click");
        retry.handled = true;
        expect(!detector.check(retry, 250) && retry.clicks == 1, "cooldown");
        expect(detector.check(retry, 900) && retry.clicks == 2, "retry");
        System.out.println(count + " checks passed");
    }
}
