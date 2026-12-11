package com.ssafy.mapmates.overseas;

import java.net.URI;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 위키미디어 썸네일 주소의 크기를 허용된 값으로 맞춘다.
 * 위키미디어는 정해진 폭(https://w.wiki/GHai)의 썸네일만 주고, 400px 처럼 다른 폭을 요청하면 HTTP 400 으로 거절한다.
 * OpenTripMap 이 주는 미리보기 주소는 긴 변을 400px 로 맞춘 임의의 폭이라 그대로 쓰면 사진이 보이지 않는다.
 */
final class WikimediaImage {
    /** 위키미디어가 허용하는 썸네일 폭(px) */
    private static final int[] ALLOWED = { 20, 40, 60, 120, 250, 330, 500, 960, 1280, 1920, 3840 };
    /** 바꿀 때의 최소 폭. 세로로 긴 사진은 원래 폭이 200px 안팎이라 그대로 올리면 카드에서 흐리다 */
    private static final int MIN_WIDTH = 330;
    /** 파일 이름 앞의 폭 표기: "400px-", "langko-330px-", "lossy-page1-640px-" */
    private static final Pattern WIDTH = Pattern.compile("/((?:[a-z0-9]+-)*)(\\d{1,5})px-(?=[^/]*$)");

    private WikimediaImage() {}

    /** 허용되지 않는 폭이면 그보다 큰 허용 폭으로 바꾼 주소. 위키미디어 썸네일이 아니거나 이미 허용된 폭이면 그대로 돌려준다. */
    static String fixWidth(String url) {
        if (url == null || !url.contains("wikimedia.org/") || !url.contains("/thumb/") || !isWikimediaHost(url)) return url;
        Matcher m = WIDTH.matcher(url);
        if (!m.find()) return url;
        int width = Integer.parseInt(m.group(2));
        int allowed = allowedWidth(width);
        return allowed == width ? url : url.substring(0, m.start(2)) + allowed + url.substring(m.end(2));
    }

    private static int allowedWidth(int width) {
        for (int w : ALLOWED) if (w == width) return width;
        for (int w : ALLOWED) if (w >= width && w >= MIN_WIDTH) return w;
        return ALLOWED[ALLOWED.length - 1];
    }

    private static boolean isWikimediaHost(String url) {
        try {
            String host = URI.create(url).getHost();
            return host != null && host.endsWith(".wikimedia.org");
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
