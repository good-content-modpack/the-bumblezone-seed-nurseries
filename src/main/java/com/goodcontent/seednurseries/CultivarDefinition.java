package com.goodcontent.seednurseries;

import java.util.List;

public record CultivarDefinition(
    String id,
    String seedItem,
    List<String> plantBlocks,
    List<String> produce,
    String growthForm,
    String maturityRule,
    String placementAdapter,
    String propagationAnchor,
    List<String> originDimensions
) {
    public CultivarDefinition {
        plantBlocks = List.copyOf(plantBlocks);
        produce = List.copyOf(produce);
        originDimensions = List.copyOf(originDimensions);
    }
}
