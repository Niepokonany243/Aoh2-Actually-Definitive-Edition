package age.of.civilizations2.jakowski.lukasz;

/**
 * Mass-build brush / middle-click-hover construction (R13.96).
 *
 * Enabled from the Buildings & Research menu: select any unlocked building,
 * toggle the brush, then middle-drag (or hover-paint) over your provinces to
 * construct it. Dedupes per stroke and respects ownership, occupation, tech,
 * gold and movement points. Save-compatible: no new fields on disk.
 */
public final class BuildingBrush {
    public static boolean enabled = false;
    public static int typeId = -1;
    private static int lastProvince = -1;
    private static int builtThisStroke = 0;

    private BuildingBrush() {}

    public static void setEnabled(boolean on, int buildingType) {
        enabled = on;
        typeId = buildingType;
        lastProvince = -1;
        builtThisStroke = 0;
    }

    public static void endStroke() {
        lastProvince = -1;
        if (builtThisStroke > 0) {
            int playerCiv = CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId();
            CFG.gameAction.updateInGame_ProvinceInfo();
            CFG.menus.updateInGameTopAll(playerCiv);
            if (CFG.menus.getInGame_ProvincemMore_Visible()) CFG.menus.setVisible_InGame_ProvinceMore(true, true);
            CFG.toastM.addM("Mass built: " + builtThisStroke, CFG.COLOR_POSITIVE);
        }
        builtThisStroke = 0;
    }

    /** Construct one building in a province on behalf of the active player. */
    public static boolean constructInProvince(int provinceID, int buildingType, int civID) {
        if (provinceID < 0 || provinceID >= CFG.core.getProvinSize()) return false;
        Province prov = CFG.core.getProv(provinceID);
        if (prov.getCivId() != civID || prov.isOccupied() || prov.getWastelandLvl() >= 0) return false;
        if (!BuildingResearchSystem.isUnlocked(CFG.core.getCiv(civID), buildingType)) return false;
        BuildingCatalog.BuildingType bt = BuildingCatalog.get(buildingType);
        if (bt == null) return false;
        int level = BuildingCatalog.getLevel(prov, buildingType);
        if (level >= bt.maxLevel) return false;
        if (CFG.core.getCiv(civID).getTechLevel() + 0.001f < bt.minTech) return false;
        int cost = BuildingCatalog.getBuildCost(prov, buildingType, level);
        Civilization civ = CFG.core.getCiv(civID);
        if (civ.getGold() < cost) return false;
        int mpCost = buildingType < BuildingCatalog.LEGACY_COUNT ? 4 : 2;
        if (civ.getMovemPoints() < mpCost) return false;
        civ.setGold(civ.getGold() - cost);
        civ.setMovementPoints(civ.getMovemPoints() - mpCost);
        if (buildingType < BuildingCatalog.LEGACY_COUNT) {
            age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.setLegacyLevel(prov, buildingType, level + 1);
            BuildingCatalog.invalidateCache();
        } else {
            BuildingCatalog.setLevel(prov, buildingType, level + 1);
        }
        ProvinceMesh.markDirty(provinceID);
        return true;
    }

    /** Called on live mouse movement while the brush and middle-drag are active. */
    public static void paintHovered(int nPosX, int nPosY) {
        if (!enabled || typeId < 0 || CFG.core == null || CFG.menus == null || !CFG.menus.getInGameView()) return;
        int playerCiv = CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId();
        int provID = CFG.menus.getHoveredProvinceID();
        if (provID < 0) {
            com.badlogic.gdx.math.Vector2 world = age.of.civilizations2.jakowski.lukasz.MapTransform.screenToWorld(nPosX, nPosY);
            provID = CFG.core.setProvinceID_HoverAProvince_Clean((int)world.x, (int)world.y);
        }
        if (provID < 0 || provID == lastProvince) return;
        lastProvince = provID;
        if (constructInProvince(provID, typeId, playerCiv)) builtThisStroke++;
    }
}
