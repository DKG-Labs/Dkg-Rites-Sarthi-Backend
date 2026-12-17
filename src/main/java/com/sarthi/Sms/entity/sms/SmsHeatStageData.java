package com.sarthi.Sms.entity.sms;

import java.math.BigDecimal;

/**
 * Stage fields shared by SMS 2 / SMS 3 heat details (Lombok getters implement it), so stage ownership
 * (who filled each stage first) is handled once for both.
 * Stages: 1 Converter, 2 Degassing, 3 Casting, 4 Chemical Analysis, 5 Bloom Details.
 */
public interface SmsHeatStageData {

    int STAGE_COUNT = 5;

    Integer getTurnDownTemp();
    String getTurnDownTempWv();
    BigDecimal getDegassingVacuum();
    Integer getDegassingDuration();
    String getDegassingVacuumWv();
    String getDegassingDurationWv();
    Integer getCastingTemp();
    Integer getCastingTemp2();
    String getCasterNo();
    String getSequenceNo();
    BigDecimal getHydris();
    Boolean getIsProbeDipped();
    Boolean getIsHydrogenBw80And100();
    BigDecimal getNitrogen();
    BigDecimal getOxygen();
    String getSentToLadle();
    Integer getNoOfPrimeBlooms();
    BigDecimal getPrimeBloomsLength();
    BigDecimal getPrimeBloomsTotalLength();
    BigDecimal getWeightOfPrimeBlooms();
    Integer getNoOfCoBlooms();
    BigDecimal getCoBloomsLength();
    BigDecimal getCoBloomsTotalLength();
    BigDecimal getWeightOfCoBlooms();
    Integer getNoOfRejectedBlooms();
    BigDecimal getRejectedBloomsLength();
    BigDecimal getRejectedBloomsTotalLength();
    BigDecimal getWeightOfRejectedBlooms();
    BigDecimal getTotalCastWt();

    Integer getStage1FilledBy();
    Integer getStage2FilledBy();
    Integer getStage3FilledBy();
    Integer getStage4FilledBy();
    Integer getStage5FilledBy();
    void setStage1FilledBy(Integer userId);
    void setStage2FilledBy(Integer userId);
    void setStage3FilledBy(Integer userId);
    void setStage4FilledBy(Integer userId);
    void setStage5FilledBy(Integer userId);

    /** Stage (1–5) has any value entered; unticked checkboxes do not count. */
    default boolean hasStageData(int stage) {
        return switch (stage) {
            case 1 -> anyFilled(getTurnDownTemp(), getTurnDownTempWv());
            case 2 -> anyFilled(getDegassingVacuum(), getDegassingDuration(), getDegassingVacuumWv(), getDegassingDurationWv());
            case 3 -> anyFilled(getCastingTemp(), getCastingTemp2(), getCasterNo(), getSequenceNo(), getHydris(),
                    getIsProbeDipped(), getIsHydrogenBw80And100());
            case 4 -> anyFilled(getNitrogen(), getOxygen(), getSentToLadle());
            case 5 -> anyFilled(getNoOfPrimeBlooms(), getPrimeBloomsLength(), getPrimeBloomsTotalLength(), getWeightOfPrimeBlooms(),
                    getNoOfCoBlooms(), getCoBloomsLength(), getCoBloomsTotalLength(), getWeightOfCoBlooms(),
                    getNoOfRejectedBlooms(), getRejectedBloomsLength(), getRejectedBloomsTotalLength(), getWeightOfRejectedBlooms(),
                    getTotalCastWt());
            default -> false;
        };
    }

    default Integer getStageFilledBy(int stage) {
        return switch (stage) {
            case 1 -> getStage1FilledBy();
            case 2 -> getStage2FilledBy();
            case 3 -> getStage3FilledBy();
            case 4 -> getStage4FilledBy();
            case 5 -> getStage5FilledBy();
            default -> null;
        };
    }

    default void setStageFilledBy(int stage, Integer userId) {
        switch (stage) {
            case 1 -> setStage1FilledBy(userId);
            case 2 -> setStage2FilledBy(userId);
            case 3 -> setStage3FilledBy(userId);
            case 4 -> setStage4FilledBy(userId);
            case 5 -> setStage5FilledBy(userId);
            default -> { }
        }
    }

    private static boolean anyFilled(Object... values) {
        for (Object v : values) {
            if (v == null || Boolean.FALSE.equals(v) || (v instanceof String s && s.isBlank())) continue;
            return true;
        }
        return false;
    }
}
