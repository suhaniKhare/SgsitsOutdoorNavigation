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

public class PathArrowRenderer {

    private final Context context;
    private final Scene scene;
    private ModelRenderable arrowRenderable;
    private AnchorNode currentArrowNode;

    public PathArrowRenderer(Context context, Scene scene) {
        this.context = context;
        this.scene = scene;
    }

    public void loadModel(Runnable onLoaded, Runnable onFailed) {
        ModelRenderable.builder()
                .setSource(context, Uri.parse("arrow.glb"))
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

    public boolean isReady() {
        return arrowRenderable != null;
    }

    public void clearArrow() {
        if (currentArrowNode != null) {
            currentArrowNode.setParent(null);
            if (currentArrowNode.getAnchor() != null) {
                currentArrowNode.getAnchor().detach();
            }
            currentArrowNode = null;
        }
    }

    public void placeArrow(Anchor anchor, float bearingDegrees) {
        if (arrowRenderable == null) return;

        clearArrow();

        currentArrowNode = new AnchorNode(anchor);
        currentArrowNode.setParent(scene);

        Node modelNode = new Node();
        modelNode.setParent(currentArrowNode);
        modelNode.setRenderable(arrowRenderable);

        modelNode.setLocalScale(new Vector3(0.8f, 0.8f, 0.8f));

        Quaternion rotation = Quaternion.axisAngle(new Vector3(0f, 1f, 0f), bearingDegrees);
        modelNode.setLocalRotation(rotation);
    }
}