package com.sarthi.SRailPad.annexure.service;

import com.sarthi.SRailPad.annexure.dto.RailpadAnnexureResponseDto;

/**
 * RPF (Rail Pad final call) annexures I–VIII, one method per annexure like the ERC AnnexureService.
 * Each returns only the saved final test rows its annexure prints. icNumber is optional:
 * when blank the call no. is tried as the IC key.
 */
public interface RailpadAnnexureService {

    /** Annexure-I: polymer content (from the TGA periodic test). */
    RailpadAnnexureResponseDto getPolymerContent(String callNo, String icNumber);

    /** Annexure-II: polymer identification, specific gravity, ash content. */
    RailpadAnnexureResponseDto getComposition(String callNo, String icNumber);

    /** Annexure-III: visual check. */
    RailpadAnnexureResponseDto getVisual(String callNo, String icNumber);

    /** Annexure-IV: dimension check. */
    RailpadAnnexureResponseDto getDimension(String callNo, String icNumber);

    /** Annexure-V: hardness, tensile, elongation, modulus, compression/tension set, load, electrical resistance. */
    RailpadAnnexureResponseDto getPhysical(String callNo, String icNumber);

    /** Annexure-VI: resilience, ozone, durability, TGA, abrasion. */
    RailpadAnnexureResponseDto getResilience(String callNo, String icNumber);

    /** Annexure-VII: NCRGRSP peel adhesion + breaking load; CGRSP adhesion + secant stiffness. */
    RailpadAnnexureResponseDto getAdhesion(String callNo, String icNumber);

    /** Annexure-VIII: NCRGRSP nylon cord; CGRSP / GRSP weight check. */
    RailpadAnnexureResponseDto getNylonCordWeight(String callNo, String icNumber);

    /** Names of the IEs who entered process records (created_by user ids) — Annexure-A footer. id → name. */
    java.util.Map<String, String> getUserNames(java.util.List<Integer> userIds);

    /** Inspection & Test Plan: every final test of the call, for the ITP observation column. */
    RailpadAnnexureResponseDto getItp(String callNo, String icNumber);
}
