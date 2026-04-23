package com.example.intent;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Một bài viết trong nguồn RSS 2.0.
 */
public class RssItem {

    @NonNull
    private String title = "";
    @NonNull
    private String link = "";
    @Nullable
    private String pubDate;

    @NonNull
    public String getTitle() {
        return title;
    }

    public void setTitle(@NonNull String title) {
        this.title = title;
    }

    @NonNull
    public String getLink() {
        return link;
    }

    public void setLink(@NonNull String link) {
        this.link = link;
    }

    @Nullable
    public String getPubDate() {
        return pubDate;
    }

    public void setPubDate(@Nullable String pubDate) {
        this.pubDate = pubDate;
    }
}
