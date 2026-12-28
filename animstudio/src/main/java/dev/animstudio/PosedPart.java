package dev.animstudio;

/** Added to every ModelPart: an optional {turnX, turnY, turnZ, moveX, moveUp, moveZ} that wins over everything else. */
public interface PosedPart {
    void animstudio$pose(float[] values);
}
