package com.ssafy.mapmates.overseas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** 위키미디어 썸네일 크기 맞추기 */
class WikimediaImageTest {
    private static final String BASE = "https://upload.wikimedia.org/wikipedia/commons/thumb/a/a8/Tower.jpg/";

    @Test
    void 허용되지_않는_폭은_더_큰_허용_폭으로_바꾼다() {
        assertEquals(BASE + "500px-Tower.jpg", WikimediaImage.fixWidth(BASE + "400px-Tower.jpg"));
        assertEquals(BASE + "960px-Tower.jpg", WikimediaImage.fixWidth(BASE + "640px-Tower.jpg"));
        assertEquals(BASE + "3840px-Tower.jpg", WikimediaImage.fixWidth(BASE + "5000px-Tower.jpg"));
    }

    @Test
    void 좁은_폭은_최소_330으로_올린다() {
        assertEquals(BASE + "330px-Tower.jpg", WikimediaImage.fixWidth(BASE + "139px-Tower.jpg"));
        assertEquals(BASE + "330px-Tower.jpg", WikimediaImage.fixWidth(BASE + "300px-Tower.jpg"));
    }

    @Test
    void 이미_허용된_폭은_그대로_둔다() {
        for (int w : new int[] { 250, 330, 500, 960 }) {
            assertEquals(BASE + w + "px-Tower.jpg", WikimediaImage.fixWidth(BASE + w + "px-Tower.jpg"));
        }
    }

    @Test
    void 접두어와_쿼리는_지킨다() {
        String svg = "https://thumb.wikimedia.org/wikipedia/commons/thumb/0/0b/Logo.svg/langko-";
        assertEquals(svg + "500px-Logo.svg.png?utm_source=ko", WikimediaImage.fixWidth(svg + "400px-Logo.svg.png?utm_source=ko"));
    }

    @Test
    void 파일_이름_속의_px_는_건드리지_않는다() {
        String base = "https://upload.wikimedia.org/wikipedia/commons/thumb/a/a8/My-400px-Tower.jpg/";
        assertEquals(base + "500px-My-400px-Tower.jpg", WikimediaImage.fixWidth(base + "400px-My-400px-Tower.jpg"));
        assertEquals(base + "330px-My-400px-Tower.jpg", WikimediaImage.fixWidth(base + "330px-My-400px-Tower.jpg"));
    }

    @Test
    void 썸네일이_아니거나_다른_사이트면_그대로_둔다() {
        String original = "https://upload.wikimedia.org/wikipedia/commons/a/a8/400px-Tower.jpg";
        assertEquals(original, WikimediaImage.fixWidth(original));
        String other = "https://example.com/wikimedia.org/thumb/400px-a.jpg";
        assertEquals(other, WikimediaImage.fixWidth(other));
        assertNull(WikimediaImage.fixWidth(null));
    }
}
