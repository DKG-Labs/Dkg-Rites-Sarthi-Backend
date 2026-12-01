package com.sarthi.mapping.dto;

import java.util.List;
import java.util.Map;

/** Request / response shapes of /api/mapping-mgmt. */
public final class MappingDtos {

    private MappingDtos() {
    }

    /** Something a register row is linked to (an IE, a plant, a CM or a RIO). */
    public record Assigned(String id, String label, String rio) { }

    /** A link that can be deactivated from the Conflicts tab. a / b as in the category (e.g. plant / IE). */
    public record LinkRef(String a, String b, String label) { }

    /** One entity of a category with its mapping status. */
    public record Row(String category, String product, String entityType, String id, String name, String sub,
                      String rio, List<Assigned> assigned, String status, String reason, List<LinkRef> conflictLinks) { }

    public record Page<T>(List<T> content, long total, int page, int size) { }

    public record CategorySummary(String code, String label, int total, Map<String, Integer> counts) { }

    public record GroupSummary(String key, String label, int total, int completed, Map<String, Integer> counts) { }

    public record Summary(int total, int completed, int percent, Map<String, Integer> counts,
                          List<CategorySummary> categories, List<GroupSummary> byRio, List<GroupSummary> byProduct,
                          int minProcessIes) { }

    /** Left-hand list of the workspace (the entity being mapped). */
    public record Anchor(String id, String label, String detail, String rio, int mappedCount) { }

    /** Right-hand list of the workspace. mappedTo = the other entity it is linked to now (one-active categories). */
    public record Candidate(String id, String label, String detail, String rio, boolean mapped, String mappedTo) { }

    public record Candidates(String anchorId, String anchorLabel, String anchorRio, boolean singleChoice,
                             String note, List<Candidate> items) { }

    /** Desired full set of links for one anchor; the backend works out what to add and remove. */
    public record SaveRequest(String category, String product, String side, String anchorId,
                              List<String> targetIds, String remarks) { }

    public record DeactivateRequest(String category, String product, String a, String b, String remarks) { }

    public record SaveResult(int added, int removed, String message) { }

    public record Field(String label, List<String> values) { }

    public record EntityView(String type, String id, String title, List<Field> fields) { }

    public record Audit(Long id, String category, String categoryLabel, String product, String a, String b,
                        String action, String prevId, String newId, String prevValue, String newValue, String remarks,
                        String source, String changedBy, String changedAt) { }

    /** detail = second line (plant: vendor + vendor code; person: role). */
    public record Option(String id, String label, String detail) {
        public Option(String id, String label) { this(id, label, ""); }
    }
}
