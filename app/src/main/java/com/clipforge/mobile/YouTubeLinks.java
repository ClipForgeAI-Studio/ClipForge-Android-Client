package com.clipforge.mobile;

import java.net.URI;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Extract video links from Android's Share text and clipboard without auto-starting downloads. */
final class YouTubeLinks {
    private static final Pattern URL = Pattern.compile("https?://[^\\s<>\\\"']+", Pattern.CASE_INSENSITIVE);
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{11}");

    static List<String> parse(CharSequence text) {
        LinkedHashSet<String> result = new LinkedHashSet<>();
        if (text == null) return new ArrayList<>(result);
        Matcher matcher = URL.matcher(text);
        while (matcher.find()) {
            String token = matcher.group().replaceFirst("[),.;!\\]»”]+$", "");
            String id = videoId(token);
            if (id != null) result.add("https://www.youtube.com/watch?v=" + id);
        }
        // Also allow a list of bare YouTube IDs, one per line.
        for (String line : text.toString().split("\\r?\\n")) {
            String id = line.trim();
            if (ID.matcher(id).matches()) result.add("https://www.youtube.com/watch?v=" + id);
        }
        return new ArrayList<>(result);
    }

    static String videoId(String value) {
        try {
            URI u = new URI(value);
            String host = u.getHost(), scheme = u.getScheme();
            if (host == null || scheme == null || u.getUserInfo() != null || u.getPort() != -1) return null;
            scheme = scheme.toLowerCase(Locale.ROOT);
            host = host.toLowerCase(Locale.ROOT);
            if (!scheme.equals("http") && !scheme.equals("https")) return null;
            String path = u.getPath(), id = null;
            if (path == null) return null;
            if (host.equals("youtu.be")) {
                if (path.matches("/[A-Za-z0-9_-]{11}/?")) id = path.substring(1,12);
            } else if (host.equals("youtube.com") || host.equals("www.youtube.com") || host.equals("m.youtube.com")) {
                if (path.equals("/watch") && u.getRawQuery() != null) {
                    for (String param : u.getRawQuery().split("&")) {
                        int at = param.indexOf('=');
                        if (at >= 0 && URLDecoder.decode(param.substring(0,at),"UTF-8").equals("v")) {
                            id = URLDecoder.decode(param.substring(at+1),"UTF-8"); break;
                        }
                    }
                } else if (path.matches("/(?:shorts|live|embed|v)/[A-Za-z0-9_-]{11}/?")) {
                    String[] parts=path.split("/");
                    id=parts[2];
                }
            }
            return id != null && ID.matcher(id).matches() ? id : null;
        } catch (Exception ignored) { return null; }
    }
}
