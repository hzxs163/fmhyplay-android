// SDK=~/Library/Android/sdk; org.json from maven (android.jar only has stubs); build.sh first (R.java in build/):
// javac -cp $SDK/platforms/android-34/android.jar:libs/androidx-webkit-1.12.1.jar:json.jar -sourcepath src:build -d /tmp/cat src/me/champdev/weblock/Catalog.java test/CatalogTest.java && java -cp /tmp/cat:json.jar:$SDK/platforms/android-34/android.jar me.champdev.weblock.CatalogTest
package me.champdev.weblock;

import org.json.JSONObject;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

public class CatalogTest {
    static int fails;
    static void check(String name, boolean ok) { if (!ok) { fails++; System.out.println("FAIL " + name); } }

    public static void main(String[] a) throws Exception {
        List<Catalog.Title> list = Catalog.parseList(new String(Files.readAllBytes(Paths.get("test/fixtures/catalog.json"))), "movie");
        check("catalog has 3 titles", list.size() == 3);
        Catalog.Title t = list.get(0);
        check("title has id and name", t.id.startsWith("tt") && !t.name.isEmpty());
        check("poster upgraded from small to medium", !t.poster.contains("/poster/small/") && t.poster.startsWith("http"));
        check("movie type kept", t.type.equals("movie") && !t.series());

        JSONObject meta = new JSONObject(new String(Files.readAllBytes(Paths.get("test/fixtures/series-meta.json")))).getJSONObject("meta");
        Catalog.Title s = Catalog.parse(meta, "series");
        check("series name", s.name.equals("Breaking Bad"));
        check("genres joined", s.genres.contains("Crime") && s.genres.contains(" · "));
        check("specials (season 0) dropped", s.episodes.stream().noneMatch(e -> e.season < 1));
        check("one season counted", Catalog.seasons(s) == 1);
        check("episode fields", !s.episodes.isEmpty() && s.episodes.get(0).number >= 1 && !s.episodes.get(0).title.isEmpty());
        check("overview present", !s.overview.isEmpty());
        check("garbage gives empty list", Catalog.parseList("<html>nope</html>", "movie").isEmpty());

        List<Catalog.Title> local = Catalog.parseTmdb(new String(Files.readAllBytes(Paths.get("test/fixtures/tmdb-language.json")), java.nio.charset.StandardCharsets.UTF_8), "movie");
        check("TMDB titles without an IMDb link are dropped", local.size() == 2);
        check("TMDB title goes by its IMDb id, TMDB id kept", local.get(0).id.startsWith("tt") && local.get(0).tmdb.matches("\\d+") && !local.get(0).poster.isEmpty());
        check("TMDB garbage gives empty list", Catalog.parseTmdb("<html>", "movie").isEmpty());
        check("India has Hindi first", Catalog.languages("IN")[0].equals("Hindi") && Catalog.languages("IN").length > 3);
        check("no local list for an unknown country", Catalog.languages("ZZ").length == 0 && Catalog.languages("").length == 0 && Catalog.languages("I").length == 0);
        check("the UK is in the list, with English", Catalog.languages("GB").length == 1 && Catalog.languages("GB")[0].equals("English"));
        check("backdrop from the IMDb id", Catalog.backdrop(local.get(0)).startsWith("http") && Catalog.backdrop(new Catalog.Title()).isEmpty());

        check("start year of a range", Catalog.startYear("2002-2007") == 2002 && Catalog.startYear("2020–") == 2020 && Catalog.startYear("") == 0);
        long today = java.time.LocalDate.parse("2026-11-07").toEpochDay();
        Catalog.Title m = new Catalog.Title();
        m.released = "2026-10-02T00:00:00.000Z";
        check("movie out 36 days is new", Catalog.isNew(m, today));
        m.released = "2026-11-06T00:00:00.000Z";
        check("movie out yesterday is new (CAM)", Catalog.isNew(m, today));
        m.released = "2026-11-20T00:00:00.000Z";
        check("movie not out yet is not", !Catalog.isNew(m, today));
        m.released = "2026-01-02T00:00:00.000Z";
        check("movie out 309 days is old", !Catalog.isNew(m, today));
        m.released = "";
        check("no date is not new", !Catalog.isNew(m, today));
        Catalog.Title sr = new Catalog.Title();
        sr.type = "series";
        sr.released = "2026-11-01T00:00:00.000Z";
        check("series that started this week is new", Catalog.isNew(sr, today));
        sr.released = "2026-12-01T00:00:00.000Z";
        check("series not started is not", !Catalog.isNew(sr, today));
        check("released parsed", Catalog.parseList("{\"metas\":[{\"id\":\"tt1\",\"name\":\"A\",\"released\":\"2026-10-02T00:00:00.000Z\"}]}", "movie").get(0).released.startsWith("2026-10-02"));
        check("popular path", Catalog.path("movie", "genre=Comedy").equals("/catalog/movie/top/genre=Comedy.json") && Catalog.path("movie", "").equals("/catalog/movie/top.json"));
        Catalog.Title k = new Catalog.Title();
        check("kind movie", k.kind().equals("Movie"));
        k.type = "series";
        check("kind series", k.kind().equals("TV Series"));
        k.anime = true;
        check("kind anime", k.kind().equals("Anime"));
        aio();
        check("brand whole list: a short last file was its end", Catalog.brandPage(Catalog.BRAND + "marvel/movie&skip=137", false).isEmpty());
        System.out.println(fails == 0 ? "catalog tests passed" : fails + " failed");
        System.exit(fails == 0 ? 0 : 1);
    }

    static String fixture(String name) throws Exception {
        return new String(Files.readAllBytes(Paths.get("test/fixtures/" + name)), java.nio.charset.StandardCharsets.UTF_8);
    }

    /** AIOMetadata: the pasted link, the setup's rows and search, its titles under IMDb ids, and how its data joins Cinemeta's. */
    static void aio() throws Exception {
        check("aio link: manifest and slash dropped", Aio.clean(" https://h.example/stremio/u-1/manifest.json/ ").equals("https://h.example/stremio/u-1"));
        check("aio link: stremio:// is https", Aio.clean("stremio://h.example/stremio/u-1/manifest.json").equals("https://h.example/stremio/u-1"));
        check("aio link: configure page", Aio.clean("https://h.example/stremio/u-1/configure").equals("https://h.example/stremio/u-1"));
        check("aio link: not a web address", Aio.clean("ftp://h.example/x").isEmpty() && Aio.clean("hello").isEmpty() && Aio.clean("https://h.example/x?y=1").isEmpty());

        String m = fixture("aio-manifest.json");
        check("aio manifest serves meta", Aio.hasMeta(m) && !Aio.hasMeta("{\"resources\":[]}") && Aio.hasMeta("{\"resources\":[{\"name\":\"meta\"}]}"));
        List<String[]> rows = Aio.homeCatalogs(m);
        StringBuilder ids = new StringBuilder();
        for (String[] r : rows) ids.append(r[0]).append('/').append(r[1]).append(' ');
        check("aio rows: home ones in order, none needing a pick or search (" + ids + ")", ids.toString().equals("movie/tmdb.top series/tmdb.trending anime/mal.airing "));
        check("aio row has its name, without the source", rows.get(0)[2].equals("Popular") && rows.get(2)[2].equals("Airing Now"));
        check("aio names: sources dropped, own names kept", Aio.plain("TVmaze Daily Schedule").equals("Daily Schedule") && Aio.plain("Trakt: Watchlist").equals("Watchlist")
            && Aio.plain("MAL").equals("MAL") && Aio.plain("Malayalam Hits").equals("Malayalam Hits") && Aio.plain("Netflix (Movies)").equals("Netflix (Movies)"));
        check("aio search catalogs", Aio.searchCatalog(m, "movie").equals("search.movie") && Aio.searchCatalog(m, "series").equals("search.series") && Aio.searchCatalog(m, "tv").isEmpty());

        JSONObject top = new JSONObject("{\"extra\":[{\"name\":\"genre\",\"options\":[\"Action & Adventure\",\"Science Fiction\",\"Family\"]}]}");
        JSONObject must = new JSONObject("{\"extra\":[{\"name\":\"genre\",\"isRequired\":true,\"options\":[\"None\",\"Action\"]}]}");
        check("aio genres: the app's names in the setup's words", "Family".equals(Aio.option(top, "family")) && "Science Fiction".equals(Aio.option(top, "Sci-Fi"))
            && "Action & Adventure".equals(Aio.option(top, "Adventure")) && Aio.option(top, "Biography") == null);
        check("aio genres: none asked", "".equals(Aio.option(top, "")) && "None".equals(Aio.option(must, "")) && Aio.option(new JSONObject("{\"extra\":[{\"name\":\"genre\",\"isRequired\":true,\"options\":[\"2026\"]}]}"), "") == null);
        Aio.Page page = (Aio.Page) Aio.parse(fixture("aio-catalog.json"), "anime", "IN");
        check("aio page: counts what the setup served, also titles left out", page.served == 4 && page.size() == 3);
        List<Catalog.Title> anime = Aio.parse(fixture("aio-catalog.json"), "anime", "IN");
        check("aio catalog: titles without an IMDb id dropped", anime.size() == 3);
        Catalog.Title a = anime.get(0);
        check("aio catalog: mal: item goes by its IMDb id, as an anime series", a.id.matches("tt\\d+") && a.series() && a.anime && !a.poster.isEmpty());

        org.json.JSONObject meta = new JSONObject(fixture("aio-meta.json")).getJSONObject("meta");
        Catalog.Title op = Aio.title(meta, "series", "IN");
        check("aio meta: episodes counted the IMDb way", op.episodes.size() == 4 && op.episodes.get(3).season == 23 && op.episodes.get(3).number == 24);
        check("aio meta: age rating for the country on the title", op.age.equals("U/A 13+"));
        check("aio meta: logo and cast with photos", !op.logo.isEmpty() && op.people.size() == 2 && op.people.get(0)[2].startsWith("http"));
        check("aio age rating: the viewer's country, else the US", Aio.age(meta, "in").equals("U/A 13+") && Aio.age(meta, "FR").equals("TV-14") && Aio.age(new JSONObject(), "IN").isEmpty());
        check("aio age rating: not rated is none", Aio.age(new JSONObject("{\"app_extras\":{\"certification\":\"NR\"}}"), "IN").isEmpty());
        check("aio age rating: a null one is none", Aio.age(new JSONObject("{\"app_extras\":{\"certification\":null,\"certificationLocal\":null}}"), "IN").isEmpty());
        check("aio age rating: MAL's long name cut to the rating", Aio.age(new JSONObject("{\"app_extras\":{\"certification\":\"PG-13 - Teens 13 or older\"}}"), "IN").equals("PG-13"));

        Catalog.Title base = Catalog.parse(new JSONObject(fixture("series-meta.json")).getJSONObject("meta"), "series");
        String genres = base.genres, rating = base.rating;
        int cinemetaEps = base.episodes.size();
        Catalog.Title extra = new Catalog.Title();
        extra.background = "https://aio/bg.jpg";
        extra.logo = "https://aio/logo.png";
        extra.age = "TV-MA";
        extra.genres = "Other";
        extra.people.add(new String[]{"A", "B", "https://aio/a.jpg"});
        Catalog.Episode e = new Catalog.Episode();
        e.season = base.episodes.get(0).season;
        e.number = base.episodes.get(0).number;
        e.thumb = "https://aio/thumb.jpg";
        extra.episodes.add(e);
        String oldThumb = base.episodes.get(0).thumb;
        Catalog.merge(base, extra);
        check("merge: Cinemeta keeps genres and rating", base.genres.equals(genres) && base.rating.equals(rating));
        check("merge: the addon's art, logo, age and cast win", base.background.equals("https://aio/bg.jpg") && base.logo.endsWith("logo.png") && base.age.equals("TV-MA") && base.people.size() == 1);
        check("merge: the longer episode list stays", base.episodes.size() == cinemetaEps);
        check("merge: a missing picture is filled, one there is kept", oldThumb.isEmpty() ? base.episodes.get(0).thumb.equals("https://aio/thumb.jpg") : base.episodes.get(0).thumb.equals(oldThumb));
        Catalog.Title few = new Catalog.Title();
        few.episodes.add(new Catalog.Episode());
        Catalog.merge(few, op);
        check("merge: the addon's longer list replaces a shorter one", few.episodes.size() == 4 && few.episodes.get(3).season == 23);
    }
}
