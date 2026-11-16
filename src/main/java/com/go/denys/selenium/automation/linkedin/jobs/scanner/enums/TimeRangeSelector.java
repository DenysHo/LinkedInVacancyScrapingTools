package com.go.denys.selenium.automation.linkedin.jobs.scanner.enums;

public enum TimeRangeSelector {
    DAY("f_TPR-3", "r86400"),
    WEEK("f_TPR-2", "r604800"),
    MONTH("f_TPR-1", "r2592000"),
    /** No time restriction: f_TPR is not added to the search URL at all (was f_TPR=null). */
    ANY_TIME("f_TPR-0", null);


    private final String id;
    private final String range;

    private TimeRangeSelector(String id, String range) {
        this.id = id;
        this.range = range;
    }

    public String getId() {
        return id;
    }

    public String getRange() {return range;}

    @Override
    public String toString() {
        return "TimeRangeSelector{" +
                "id='" + id + '\'' +
                '}';
    }
}
