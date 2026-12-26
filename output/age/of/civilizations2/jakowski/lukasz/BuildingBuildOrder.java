package age.of.civilizations2.jakowski.lukasz;

import java.io.Serializable;

/**
 * R14.10 persistent mass-build order produced by the real province-selection brush.
 *
 * Holds real province/building IDs, the target level, remaining steps, status and
 * block reason so an order survives turns and resource/research shortfalls until
 * the target level is constructed or explicitly canceled.
 */
public final class BuildingBuildOrder implements Serializable {
    private static final long serialVersionUID = 0L;

    public static final String STATUS_QUEUED = "QUEUED";
    public static final String STATUS_NEEDS_RESEARCH = "NEEDS_RESEARCH";
    public static final String STATUS_WAITING_RESOURCES = "WAITING_RESOURCES";
    public static final String STATUS_CONSTRUCTING = "CONSTRUCTING";
    public static final String STATUS_DONE = "DONE";

    public final int provinceID;
    public final int buildingID;
    public final int targetLevel;
    public int remainingSteps;
    public String status = STATUS_QUEUED;
    public String blockReason = "";
    public int attempts = 0;

    public BuildingBuildOrder(int provinceID, int buildingID, int targetLevel, int currentLevel) {
        this.provinceID = provinceID;
        this.buildingID = buildingID;
        this.targetLevel = Math.max(1, targetLevel);
        this.remainingSteps = Math.max(0, this.targetLevel - Math.max(0, currentLevel));
    }
}
