package dev.qtiers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Trimmed copies of minemen.club's markup, so a site redesign shows up here instead of as empty nametags. */
class MinemenParserTest {
    private static final URI URI_ = URI.create("https://minemen.club/player/qdran/practice/modern");

    @Test
    void profilePage() {
        String html = """
                <html><head><title>qdran - Modern Practice | Minemen Club</title></head><body>
                <a class="practice-kit-card" href="https://minemen.club/player/qdran/practice/modern/sword">
                  <div class="practice-ranked-title" style="color:#fff"><i class="fa fa-star"></i><span>HT1</span></div>
                  <span>2,251 RATING</span></a>
                <a class="practice-kit-card" href="https://minemen.club/player/qdran/practice/modern/potion_diamond">
                  <div class="practice-ranked-title"><span>LT3</span></div>
                  <span>1,402 RATING</span></a>
                <a class="practice-kit-card" href="https://minemen.club/player/qdran/practice/modern/axe">
                  <div>Unranked</div></a>
                </body></html>""";
        TierProfile p = TierParsers.minemen(200, URI_, html).orElseThrow();
        assertEquals("qdran", p.name());
        assertEquals("Best rating 2251", p.summary());
        assertEquals(List.of("sword", "diamond_pot"), List.copyOf(p.rankings().keySet()));
        assertEquals("HT1", p.rankings().get("sword").label());
        assertEquals("LT3", p.rankings().get("diamond_pot").label());
    }

    /** Markup since December 2026: tier directly in the span, "ELO", and an overall tier after the last card. */
    @Test
    void overallTierIsNotTheLastCards() {
        String html = """
                <html><head><title>qdran - Modern Practice | Minemen Club</title></head><body>
                <a class="practice-kit-card" href="/player/qdran/practice/modern/sword">
                  <span class="practice-ranked-title" style="--tier-color: #7FB2FF">HT4</span>
                  <strong class="practice-kit-ranked-elo"><i class="fas fa-chart-simple"></i><span>1,730 ELO</span></strong></a>
                <a class="practice-kit-card" href="/player/qdran/practice/modern/smp">
                  <strong class="practice-kit-ranked-elo"><i class="fas fa-chart-simple"></i><span>1,500 ELO</span></strong></a>
                <div class="practice-global-card">
                  <span class="practice-ranked-title" style="--tier-color: #AAAAAA">LT4</span><span>1,900 ELO</span></div>
                </body></html>""";
        TierProfile p = TierParsers.minemen(200, URI_, html).orElseThrow();
        assertEquals(List.of("sword"), List.copyOf(p.rankings().keySet()));
        assertEquals("HT4", p.rankings().get("sword").label());
        assertEquals("Best rating 1730", p.summary());
    }

    @Test
    void missingPlayer() {
        assertTrue(TierParsers.minemen(404, URI_, "").isEmpty());
    }

    @Test
    void leaderboardBatch() {
        String json = """
                {"entries":[{"username":"qdran","score":"2,251","tier":{"title":"HT1"}},
                            {"username":"someone","score":"1,100","tier":null}],
                 "hasMore":true,"nextOffset":10}""";
        List<Leaderboards.Row> rows = Leaderboards.parseMinemen(json, "sword");
        assertEquals(2, rows.size());
        assertEquals(new Leaderboards.Row("qdran", "HT1", TierProfile.Ranking.tierColor(1, TierProfile.HIGH), "2,251 rating"), rows.get(0));
        assertEquals("", rows.get(1).label());
    }
}
