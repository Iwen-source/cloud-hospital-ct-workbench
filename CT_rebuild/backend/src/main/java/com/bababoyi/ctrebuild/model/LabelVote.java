package com.bababoyi.ctrebuild.model;

public record LabelVote(
    String field,
    String labelCn,
    int positiveVotes,
    int totalVotes,
    boolean positive
) {
}
