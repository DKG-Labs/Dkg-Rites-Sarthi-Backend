package com.sarthi.mapping.service;

import com.sarthi.mapping.dto.MappingDtos.Anchor;
import com.sarthi.mapping.dto.MappingDtos.Audit;
import com.sarthi.mapping.dto.MappingDtos.Candidates;
import com.sarthi.mapping.dto.MappingDtos.DeactivateRequest;
import com.sarthi.mapping.dto.MappingDtos.EntityView;
import com.sarthi.mapping.dto.MappingDtos.Option;
import com.sarthi.mapping.dto.MappingDtos.Page;
import com.sarthi.mapping.dto.MappingDtos.Row;
import com.sarthi.mapping.dto.MappingDtos.SaveRequest;
import com.sarthi.mapping.dto.MappingDtos.SaveResult;
import com.sarthi.mapping.dto.MappingDtos.Summary;

import java.util.List;

/** Admin -> Mapping Management. Every method is for Admin / Super Admin only. */
public interface MappingMgmtService {

    /** Completion and status counts by category, RIO and product. */
    Summary summary();

    /** Every entity of a category with its status; filters optional; server-side paging. */
    Page<Row> register(String category, String product, String status, String rio, String q, int page, int size);

    /** Rows in Conflict (different RIOs, more than one active, plant without RIO / not in master). */
    Page<Row> conflicts(String category, String product, int page, int size);

    /** Entities that can be the anchor (left list) of the workspace for this category / direction. */
    Page<Anchor> anchors(String category, String product, String side, String q, int page, int size);

    /** What the anchor can be mapped to: same-RIO entities plus what it is mapped to now. */
    Candidates candidates(String category, String product, String side, String anchorId);

    /** Saves the anchor's full set of links; all rules are checked first and nothing is saved if one fails. */
    SaveResult save(SaveRequest request);

    /** Removes one link (Conflicts tab); history is kept in the audit trail. */
    SaveResult deactivate(DeactivateRequest request);

    /** Everything linked to one employee, plant or RIO. */
    EntityView entity(String type, String id, String product);

    /** Picker for the 360° view. */
    List<Option> entityOptions(String type, String product, String q);

    Page<Audit> audit(String category, String entity, int page, int size);
}
