package com.dursun.atvlauncher;

/**
 * Immutable lightweight IPTV channel model shared by M3U/M3U8 parser,
 * Xtream Codes client, repository TSV cache, Home OTT strip, and IptvPlayerActivity.
 */
public final class IptvChannel {

    public final String id;
    public final int number;
    public final String name;
    public final String url;
    public final String group;
    public final String logoUrl;
    public final String userAgent;
    public final String referer;
    public final long streamId;

    public IptvChannel(
            String id,
            int number,
            String name,
            String url,
            String group,
            String logoUrl,
            String userAgent,
            String referer,
            long streamId) {
        this.id = (id != null) ? id : "";
        this.number = number;
        this.name = (name != null) ? name : "";
        this.url = (url != null) ? url : "";
        this.group = (group != null) ? group : "";
        this.logoUrl = (logoUrl != null) ? logoUrl : "";
        this.userAgent = (userAgent != null) ? userAgent : "";
        this.referer = (referer != null) ? referer : "";
        this.streamId = streamId;
    }
}
