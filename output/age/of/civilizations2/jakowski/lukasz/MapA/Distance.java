
package age.of.civilizations2.jakowski.lukasz.MapA;

import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.Province;

public class Distance {
    public static float getDistanceFromCapital(int nCapital, int toProvinceID) {
        try {
            return getDistanceFromCapital(CFG.core.getProv(nCapital), CFG.core.getProv(toProvinceID));
        }
        catch (Exception ex) {
            return CFG.map.getMpB().getMaxDistance();
        }
    }

    /** Same distance with the Province objects already resolved by the caller. */
    public static float getDistanceFromCapital(Province provinceCapital, Province provinceTo) {
        double dx = (double)provinceTo.getCeXR() - provinceCapital.getCeXR();
        double dy = (double)provinceTo.getCeYR() - provinceCapital.getCeYR();
        // x*x instead of Math.pow(x, 2.0): this runs O(civs^2) times per AI turn
        // and pow is far more expensive than a multiply.
        if (CFG.map.getIsMapWorldMap(CFG.map.getActiveMapIDN())) {
            double width = CFG.map.getMpB().getWidthReal();
            double direct = Math.sqrt(dx * dx + dy * dy);
            double wrappedLeft = Math.sqrt((dx + width) * (dx + width) + dy * dy);
            double wrappedRight = Math.sqrt((dx - width) * (dx - width) + dy * dy);
            return (float)Math.min(Math.min(wrappedLeft, wrappedRight), direct);
        }
        return (float)Math.sqrt(dx * dx + dy * dy);
    }

    public static float getDistanceFromCapital_PercOfMax(int nCapital, int toProvinceID) {
        return Distance.getDistanceFromCapital(nCapital, toProvinceID) / (float)CFG.map.getMpB().getMaxDistance();
    }

    public static float getDistanceFromAToB_PercOfMax(int nProvinceA, int nProvinceB) {
        return Distance.getDistanceFromCapital(nProvinceA, nProvinceB) / (float)CFG.map.getMpB().getMaxDistance();
    }

    public static float getManhattanDistance(int provA, int provB) {
        Province provinceA = CFG.core.getProv(provA);
        Province provinceB = CFG.core.getProv(provB);
        int xDifference = Math.abs(provinceA.getCeXR() - provinceB.getCeXR());
        int yDifference = Math.abs(provinceA.getCeYR() - provinceB.getCeYR());
        return Math.min(xDifference + yDifference, Math.abs(provinceA.getCeXR() + CFG.map.getMpB().getWidthReal() - provinceB.getCeXR()) + Math.abs(provinceA.getCeYR() - provinceB.getCeYR()));
    }

    public static float getManhattanDistance_PercOfMax(int provA, int provB) {
        Province provinceA = CFG.core.getProv(provA);
        Province provinceB = CFG.core.getProv(provB);
        int xDifference = Math.abs(provinceA.getCeXR() - provinceB.getCeXR());
        int yDifference = Math.abs(provinceA.getCeYR() - provinceB.getCeYR());
        return (float)Math.min(xDifference + yDifference, Math.abs(provinceA.getCeXR() + CFG.map.getMpB().getWidthReal() - provinceB.getCeXR()) + Math.abs(provinceA.getCeYR() - provinceB.getCeYR())) / (float)CFG.map.getMpB().getMaxDistance();
    }
}

