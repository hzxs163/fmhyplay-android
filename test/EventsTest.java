// Tests Events.java (the Sports tab's Live now and Coming up rows: what is listed and in what order). From the project folder:
// JSON=~/.gradle/caches/modules-2/files-2.1/org.json/json/20240303/ebb88e8fb5122b7506d5cf1d69f1ccdb790d22a/json-20240303.jar
// javac -cp $JSON -d /tmp/events src/me/champdev/weblock/Events.java test/EventsTest.java && java -cp /tmp/events:$JSON me.champdev.weblock.EventsTest
package me.champdev.weblock;

import java.util.List;

public class EventsTest {
    static int fails;

    static void check(String name, Object got, Object want) {
        if (!String.valueOf(got).equals(String.valueOf(want))) { fails++; System.out.println("FAIL " + name + ": got " + got + " want " + want); }
    }

    static String event(String title, String sport, long start, long end, int popularity, String countries, String links) {
        return "{\"title\":\"" + title + "\",\"sport\":\"" + sport + "\",\"start\":" + start + ",\"end\":" + end + ",\"popularity\":" + popularity
            + ",\"countries\":[" + countries + "],\"logos\":[\"https://x/a.png\"],\"links\":[" + links + "]}";
    }

    static String titles(List<Events.Event> l) {
        StringBuilder b = new StringBuilder();
        for (Events.Event e : l) b.append(e.title).append(';');
        return b.toString();
    }

    public static void main(String[] a) {
        String site = "{\"name\":\"Site\",\"url\":\"https://site.example/m/1\"}";
        String file = "{\"favorites\":{\"IN\":[\"Cricket\"]},\"events\":["
            + event("Big football", "Soccer", 100, 900, 800, "\"GB\"", site) + ","
            + event("Small cricket", "Cricket", 200, 900, 5, "", site + "," + site.replace("/m/1", "/m/2")) + ","
            + event("Over", "Soccer", 10, 50, 999, "", site) + ","
            + event("No site", "Soccer", 100, 900, 999, "", "{\"name\":\"x\",\"url\":\"javascript:1\"}") + ","
            + event("Local hockey", "Ice Hockey", 300, 900, 500, "\"CA\"", site) + "]}";
        check("ended and unlinked events are left out", titles(Events.parse(file, 500, "")), "Big football;Small cricket;Local hockey;");
        check("no country: by popularity", titles(Events.top(Events.parse(file, 500, ""), 9)), "Big football;Local hockey;Small cricket;");
        check("India: cricket first", titles(Events.top(Events.parse(file, 500, "in"), 9)), "Small cricket;Big football;Local hockey;");
        check("Canada: the game on TV there first", titles(Events.top(Events.parse(file, 500, "CA"), 9)), "Local hockey;Big football;Small cricket;");
        check("top n", Events.top(Events.parse(file, 500, ""), 2).size(), 2);
        check("two sites", Events.parse(file, 500, "").get(1).links.size(), 2);
        check("not a list", Events.parse("<html>", 500, "").size(), 0);
        System.out.println(fails == 0 ? "OK" : fails + " failed");
        if (fails != 0) System.exit(1);
    }
}
