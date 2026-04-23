package com.example.intent;

import android.util.Xml;

import androidx.annotation.NonNull;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Phân tích cú pháp RSS 2.0: lấy từng &lt;item&gt; (title, link, pubDate).
 */
public final class RssParser {

    private static final int MAX_ITEMS = 100;

    private RssParser() {
    }

    @NonNull
    public static List<RssItem> parse(@NonNull InputStream in) throws XmlPullParserException, IOException {
        XmlPullParser parser = Xml.newPullParser();
        // RSS 2.0 hầu như không dùng namespace; bật true đôi khi làm lệch tên thẻ trên vài bản phân tích
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false);
        parser.setInput(in, "UTF-8");
        int event = parser.getEventType();
        List<RssItem> items = new ArrayList<>();
        RssItem current = null;
        StringBuilder textBuf = new StringBuilder();

        while (event != XmlPullParser.END_DOCUMENT && items.size() < MAX_ITEMS) {
            String name = parser.getName();
            switch (event) {
                case XmlPullParser.START_TAG:
                    if ("item".equalsIgnoreCase(name)) {
                        current = new RssItem();
                    }
                    textBuf.setLength(0);
                    break;
                case XmlPullParser.TEXT:
                case XmlPullParser.CDSECT:
                    if (current != null && parser.getText() != null) {
                        textBuf.append(parser.getText());
                    }
                    break;
                case XmlPullParser.END_TAG:
                    if (current == null) {
                        break;
                    }
                    String text = textBuf.toString().trim();
                    if ("title".equalsIgnoreCase(name)) {
                        current.setTitle(text);
                    } else if ("link".equalsIgnoreCase(name)) {
                        current.setLink(text);
                    } else if ("guid".equalsIgnoreCase(name) && current.getLink().isEmpty() && (text.startsWith("http://") || text.startsWith("https://"))) {
                        // Một số nguồn chỉ gắn URL trong <guid>
                        current.setLink(text);
                    } else if ("pubDate".equalsIgnoreCase(name)) {
                        current.setPubDate(text.isEmpty() ? null : text);
                    } else if ("item".equalsIgnoreCase(name)) {
                        if (!current.getTitle().isEmpty() || !current.getLink().isEmpty()) {
                            items.add(current);
                        }
                        current = null;
                    }
                    textBuf.setLength(0);
                    break;
                default:
                    break;
            }
            event = parser.next();
        }
        return items;
    }
}
