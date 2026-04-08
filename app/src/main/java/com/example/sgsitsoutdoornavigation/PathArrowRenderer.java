package com.example.sgsitsoutdoornavigation;

import android.content.Context;
import android.net.Uri;

import com.google.ar.core.Anchor;
import com.google.ar.sceneform.AnchorNode;
import com.google.ar.sceneform.Node;
import com.google.ar.sceneform.Scene;
import com.google.ar.sceneform.math.Quaternion;
import com.google.ar.sceneform.math.Vector3;
import com.google.ar.sceneform.rendering.ModelRenderable;

import java.util.ArrayList;
import java.util.List;

public class PathArrowRenderer {

    private static final float ARROW_SCALE = 0.8f;
    private static final float MODEL_YAW_OFFSET_DEGREES = 0f;

    private final Context context;
    private final Scene scene;
    private ModelRenderable arrowRenderable;
    private List<AnchorNode> arrowNodes = new ArrayList<>();

    public PathArrowRenderer(Context context, Scene scene) {
        this.context = context;
        this.scene = scene;
    }

    public void loadModel(Runnable onLoaded, Runnable onFailed) {
        ModelRenderable.builder()
                .setSource(context, Uri.parse("arrow.glb"))
                .setIsFilamentGltf(true)
                .build()
                .thenAccept(renderable -> {
                    arrowRenderable = renderable;
                    if (onLoaded != null) {
                        onLoaded.run();
                    }
                })
                .exceptionally(throwable -> {
                    throwable.printStackTrace();
                    if (onFailed != null) {
                        onFailed.run();
                    }
                    return null;
                });
    }

    //clearArrows() removes all currently placed AR arrow nodes from the scene and detaches their anchors. In simple words, it clears the old arrows so new arrows can be placed again without duplicates.
    public void clearArrows() {
        for (AnchorNode node : arrowNodes) {
            node.setParent(null);
            if (node.getAnchor() != null) {
                node.getAnchor().detach();
            }
        }
        arrowNodes.clear();
    }

    public void addArrow(Anchor anchor, float bearingDegrees) {
        if (arrowRenderable == null || anchor == null) return;

        AnchorNode newArrowNode = new AnchorNode(anchor);
        newArrowNode.setParent(scene);

        Node modelNode = new Node();
        modelNode.setParent(newArrowNode);
        modelNode.setRenderable(arrowRenderable);

        modelNode.setLocalScale(new Vector3(ARROW_SCALE, ARROW_SCALE, ARROW_SCALE));

        Quaternion rotation = Quaternion.axisAngle(
                new Vector3(0f, 1f, 0f),
                bearingDegrees + MODEL_YAW_OFFSET_DEGREES
        );
        modelNode.setLocalRotation(rotation);
        
        arrowNodes.add(newArrowNode);
    }
}
