package com.bababoyi.ctrebuild.model;

import java.util.List;
import java.util.Map;

public record CaseSummary(
    String id,
    int number,
    String folder,
    String path,
    String category,
    String summary,
    List<String> sequences,
    Map<String, Double> probabilities,
    List<LabelVote> consensus,
    boolean hasArtifactMask
) {
}
