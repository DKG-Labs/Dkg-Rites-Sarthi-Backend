package com.sarthi.railpaddrawing.repository;

import com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.List;

/** Read queries for the Rail Pad drawing masters (tables from V20261208_002 / _003). One query per table, no N+1. */
public interface RailPadDrawingQueryRepository extends Repository<RailInspectionCall, Long> {

    /** [0] id, [1] name, [2] family, [3] thickness_mm, [4] sort_order, [5] active */
    @Query(value = "SELECT id, name, family, thickness_mm, sort_order, active FROM railpad_pad_type ORDER BY sort_order, id",
            nativeQuery = true)
    List<Object[]> findPadTypes();

    /** GRSP + CGRSP: [0] family, [1] id, [2] pad type name, [3] drawing_no, [4] label, [5] max_weight_g, [6] weight_test, [7] sort_order, [8] active */
    @Query(value = """
        SELECT 'GRSP', d.id, t.name, d.drawing_no, d.label, d.max_weight_g, d.weight_test, d.sort_order, d.active
        FROM railpad_grsp_drawing d JOIN railpad_pad_type t ON t.id = d.pad_type_id
        UNION ALL
        SELECT 'CGRSP', d.id, t.name, d.drawing_no, d.label, d.max_weight_g, d.weight_test, d.sort_order, d.active
        FROM railpad_cgrsp_drawing d JOIN railpad_pad_type t ON t.id = d.pad_type_id
        ORDER BY 1, 3, 8, 2
        """, nativeQuery = true)
    List<Object[]> findGrspAndCgrspDrawings();

    /** [0] id, [1] code, [2] label, [3] is_6mm, [4] is_10mm, [5] sort_order, [6] active */
    @Query(value = "SELECT id, code, label, is_6mm, is_10mm, sort_order, active FROM railpad_ncrgrsp_drawing ORDER BY sort_order, id",
            nativeQuery = true)
    List<Object[]> findNcrgrspDrawings();

    /** All parts (drawing_id NULL = production declaration list): [0] id, [1] drawing_id, [2] part_drawing_no, [3] qty_per_set, [4] description, [5] sort_order, [6] active */
    @Query(value = """
        SELECT id, drawing_id, part_drawing_no, qty_per_set, description, sort_order, active
        FROM railpad_ncrgrsp_part ORDER BY drawing_id, sort_order, id
        """, nativeQuery = true)
    List<Object[]> findNcrgrspParts();
}
