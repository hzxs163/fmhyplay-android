package me.champdev.weblock;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Sports events on now and coming up (the "events" sources, read by Sources.events): each names the sites showing it. The Sports tab lists them. */
final class Events {
    static final class Event {
        String title = "", league = "", sport = "";
        long start, end;   // seconds
        double score;      // what to list first: how big the game is, more for a sport your country follows or a game on TV there
        final List<String> logos = new ArrayList<>();
        final List<String[]> links = new ArrayList<>();   // site name, address
    }

    /**
     * An events file as events, in its own order; ones without a name, a time or a site to open are left out, and so are those over
     * by `now` (seconds). `region` is your country's two letters ("" when unknown): its sports and the games on TV there score higher.
     */
    static List<Event> parse(String json, long now, String region) {
        List<Event> out = new ArrayList<>();
        try {
            JSONObject file = new JSONObject(json), favorites = file.optJSONObject("favorites");
            JSONArray list = file.optJSONArray("events"), mine = favorites == null ? null : favorites.optJSONArray(region.toUpperCase(java.util.Locale.ROOT));
            for (int i = 0; list != null && i < list.length(); i++) {
                JSONObject o = list.getJSONObject(i);
                Event e = new Event();
                e.title = o.optString("title").trim();
                e.league = o.optString("league").trim();
                e.sport = o.optString("sport").trim();
                e.start = o.optLong("start");
                e.end = o.optLong("end");
                JSONArray logos = o.optJSONArray("logos"), links = o.optJSONArray("links");
                for (int j = 0; logos != null && j < logos.length() && j < 2; j++) if (logos.optString(j).startsWith("http")) e.logos.add(logos.optString(j));
                for (int j = 0; links != null && j < links.length(); j++) {
                    JSONObject l = links.optJSONObject(j);
                    if (l != null && l.optString("url").matches("(?i)https?://.+")) e.links.add(new String[]{l.optString("name", l.optString("url")), l.optString("url")});
                }
                e.score = 1 + o.optDouble("popularity", 0);
                JSONArray shown = o.optJSONArray("countries");
                for (int j = 0; shown != null && j < shown.length(); j++) if (shown.optString(j).equalsIgnoreCase(region)) e.score *= 2;
                // your country's sports come before every other game, its first sport first (a small cricket match beats a big football one in India)
                for (int j = 0; mine != null && j < mine.length(); j++) if (mine.optString(j).equals(e.sport)) e.score += 1e9 * (10 - Math.min(j, 9));
                if (!e.title.isEmpty() && e.start > 0 && e.end > now && !e.links.isEmpty()) out.add(e);
            }
        } catch (org.json.JSONException ignored) { }   // not an events file: nothing to show
        return out;
    }

    /** The `most` highest-scoring of these, biggest first. */
    static List<Event> top(List<Event> list, int most) {
        List<Event> out = new ArrayList<>(list);
        out.sort((a, b) -> b.score != a.score ? Double.compare(b.score, a.score) : Long.compare(a.start, b.start));
        return out.subList(0, Math.min(most, out.size()));
    }
}
