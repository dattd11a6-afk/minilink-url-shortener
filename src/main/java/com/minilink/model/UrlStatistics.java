package com.minilink.model;

import java.util.List;

public final class UrlStatistics {
    private UrlStatistics() {}

    public record DailyCount(String date, long clicks) {}
    public record HourlyCount(int hour, long clicks) {}
    public record LabelCount(String label, long count) {}
    public record TopUrl(String shortCode, String originalUrl, long clicks) {}

    public record StatusCounts(
            long all,
            long active,
            long inactive,
            long expired,
            long trash
    ) {}

    public record Overview(
            long totalUrls,
            long activeUrls,
            long disabledUrls,
            long expiredUrls,
            long totalClicks,
            long clicksToday,
            long clicksInRange,
            String range,
            String startDate,
            String endDate,
            List<DailyCount> dailyClicks,
            List<TopUrl> topUrls
    ) {}

    public record UrlDetail(
            long urlId,
            String shortCode,
            String originalUrl,
            boolean active,
            long totalClicks,
            long uniqueClicks,
            long clicks24h,
            long clicks7d,
            long clicks30d,
            List<DailyCount> dailyClicks,
            List<HourlyCount> hourlyClicks,
            List<LabelCount> topReferers,
            List<LabelCount> devices,
            List<LabelCount> browsers,
            List<LabelCount> operatingSystems
    ) {}

    public record UrlListItem(
            long id,
            String shortCode,
            String originalUrl,
            String title,
            String createdAt,
            String updatedAt,
            String expiresAt,
            String deletedAt,
            boolean active,
            int redirectType,
            long totalClicks
    ) {}

    public record PagedUrls(
            List<UrlListItem> items,
            int page,
            int size,
            long totalItems,
            int totalPages
    ) {}
}