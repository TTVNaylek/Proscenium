package fr.naylek.proscenium.screen;

import fr.naylek.proscenium.hud.Box;
import fr.naylek.proscenium.hud.HudGeometry;
import fr.naylek.proscenium.hud.Placement;

/** Where the panel stands. A panel larger than the window shrinks, by whole screen pixels so that it stays crisp. */
record ScreenLayout(double left, double top, float scale) {
    static ScreenLayout of(ScreenModel.Panel panel, int screenW, int screenH, double guiScale) {
        double fit = Math.min((double) screenW / panel.width(), (double) screenH / panel.height());
        float scale = fit >= 1.0 ? 1F : (float) (Math.max(1.0, Math.floor(guiScale * fit)) / guiScale);
        Box box = HudGeometry.box(new Placement(panel.anchor(), panel.x(), panel.y(), 1F, "", true), panel.width(),
                panel.height(), screenW, screenH, scale);
        return new ScreenLayout(Math.round(box.x() * guiScale) / guiScale, Math.round(box.y() * guiScale) / guiScale, scale);
    }

    double localX(double x) {
        return (x - left) / scale;
    }

    double localY(double y) {
        return (y - top) / scale;
    }
}
