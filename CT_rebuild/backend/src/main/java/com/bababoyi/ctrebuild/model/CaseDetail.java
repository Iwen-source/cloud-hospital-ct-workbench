package com.bababoyi.ctrebuild.model;

import java.util.List;
import java.util.Map;

public record CaseDetail(
    String id,
    int number,
    String folder,
    String path,
    String category,
    List<String> sequences,
    String preferredInputPath,
    Map<String, String> rawRead,
    Map<String, String> rawProbability,
    Map<String, Double> probabilities,
    List<LabelVote> consensus,
    String artifactMaskPath,
    boolean hasArtifactMask
) {
}
