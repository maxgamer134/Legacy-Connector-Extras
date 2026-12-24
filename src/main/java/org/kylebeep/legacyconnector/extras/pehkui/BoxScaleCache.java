package org.kylebeep.legacyconnector.extras.pehkui;

/**
 * An entity's copy of its Pehkui interaction box width and height scales. It is kept only while Pehkui's own cached scale is valid and is cleared
 * whenever Pehkui clears that one ({@code PehkuiScaleDataMixin}), so it is never older than {@code ScaleData.getScale()}. NaN: not cached.
 */
public interface BoxScaleCache {
    float legacyconnector_extras$boxScale(boolean height);

    void legacyconnector_extras$setBoxScale(boolean height, float scale);
}
