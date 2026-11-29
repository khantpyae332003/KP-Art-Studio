package com.kp.artstudio.creative.templates;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Editable, versioned template catalog producing multi-layer Scene JSON documents.
 * Every template contains real editable shape/text/placeholder layers (never flattened raster screenshots).
 */
public final class TemplateCatalog {
    public static final class TemplateSpec {
        public final String id;
        public final String category;
        public final String title;
        public final int width;
        public final int height;
        public final int bgColor;
        public final int accentColor;
        public final int textColor;
        public final String heading;
        public final String caption;
        public final String accentShape;

        TemplateSpec(String id, String category, String title, int width, int height,
                     int bgColor, int accentColor, int textColor,
                     String heading, String caption, String accentShape) {
            this.id = id;
            this.category = category;
            this.title = title;
            this.width = width;
            this.height = height;
            this.bgColor = bgColor;
            this.accentColor = accentColor;
            this.textColor = textColor;
            this.heading = heading;
            this.caption = caption;
            this.accentShape = accentShape;
        }
    }

    private static final Map<String, TemplateSpec> REGISTRY = new LinkedHashMap<>();
    private static final List<TemplateSpec> ORDERED = new ArrayList<>();

    static {
        reg("post_minimal_mint", "post", "Minimal Mint Post", 1080, 1080, 0xff0f172a, 0xff64e6ca, 0xfff8fafc,
                "NEW COLLECTION", "Crafted offline in KP Art Studio", "rounded");
        reg("post_warm_editorial", "post", "Warm Editorial Post", 1080, 1080, 0xfffef3c7, 0xffd97706, 0xff1f2937,
                "DAILY JOURNAL", "Notes, sketches & stories", "diamond");
        reg("story_neon_promo", "story", "Neon Promo Story", 1080, 1920, 0xff090d16, 0xffff2a85, 0xffffffff,
                "WEEKEND DROP", "Swipe up for details", "burst_8");
        reg("story_botanical_card", "story", "Botanical Story", 1080, 1920, 0xff14281d, 0xff86efac, 0xfff0fdf4,
                "MORNING NOTES", "Slow mornings & warm tea", "ellipse");
        reg("banner_studio_wide", "banner", "Studio Wide Banner", 1600, 600, 0xff1e293b, 0xff38bdf8, 0xfff8fafc,
                "KP ART STUDIO", "Offline creative tools for Android", "ribbon_tag");
        reg("thumbnail_creator", "thumbnail", "Creator Video Thumbnail", 1280, 720, 0xff18181b, 0xfffacc15, 0xffffffff,
                "HOW IT WORKS", "Step-by-step guide", "arrow");
        reg("flyer_community_event", "flyer", "Community Event Flyer", 1080, 1440, 0xff1e1b4b, 0xffa78bfa, 0xfff5f3ff,
                "OPEN WORKSHOP", "Saturday · 10:00 AM · Main Hall", "shield");
        reg("poster_exhibition", "poster", "Modern Exhibition Poster", 1080, 1520, 0xff111827, 0xfff43f5e, 0xfff9fafb,
                "FORM & COLOR", "Autumn Design Showcase", "hexagon");
        reg("product_card_clean", "product_card", "Clean Product Card", 1080, 1080, 0xfff8fafc, 0xff0ea5e9, 0xff0f172a,
                "HANDCRAFTED", "Limited small-batch edition", "pill_badge");
        reg("business_card_slate", "business_card", "Slate Business Card", 1050, 600, 0xff0f172a, 0xff2dd4bf, 0xfff1f5f9,
                "STUDIO DESIGNER", "Visual Identity & Illustration", "frame_corner");
        reg("invitation_celebration", "invitation", "Celebration Invitation", 1080, 1440, 0xff2e1065, 0xfffbbf24, 0xfffefce8,
                "YOU ARE INVITED", "Join us for an evening gathering", "star");
        reg("birthday_greeting", "birthday", "Birthday Greeting Card", 1080, 1350, 0xff4c0519, 0xfffb7185, 0xfffff1f2,
                "HAPPY BIRTHDAY", "Wishing you joy and bright days", "heart");
        reg("logo_monogram", "logo", "Geometric Monogram Logo", 1024, 1024, 0xff0b1320, 0xff64e6ca, 0xffffffff,
                "KP", "CREATIVE STUDIO", "octagon");
        reg("wallpaper_midnight", "wallpaper", "Midnight Abstract Wallpaper", 1080, 2400, 0xff070b14, 0xff6366f1, 0xffe0e7ff,
                "STAY CURIOUS", "Create something every day", "crescent");
    }

    private TemplateCatalog() {}

    private static void reg(String id, String category, String title, int w, int h,
                            int bgColor, int accentColor, int textColor,
                            String heading, String caption, String accentShape) {
        TemplateSpec spec = new TemplateSpec(id, category, title, w, h, bgColor, accentColor, textColor, heading, caption, accentShape);
        REGISTRY.put(id, spec);
        ORDERED.add(spec);
    }

    public static List<TemplateSpec> all() {
        return Collections.unmodifiableList(ORDERED);
    }

    public static TemplateSpec find(String id) {
        return id == null ? null : REGISTRY.get(id);
    }

    public static JSONObject buildSceneJson(TemplateSpec spec) {
        try {
            JSONObject scene = new JSONObject();
            scene.put("schema", 1);
            scene.put("title", spec.title);
            scene.put("width", spec.width);
            scene.put("height", spec.height);
            scene.put("templateId", spec.id);

            JSONArray layers = new JSONArray();
            layers.put(shapeLayer("Background", "rectangle", 0, 0, spec.width, spec.height, spec.bgColor, true));

            float minDim = Math.min(spec.width, spec.height);
            float accentSize = minDim * 0.42f;
            layers.put(shapeLayer("Accent", spec.accentShape,
                    (spec.width - accentSize) * 0.5f, spec.height * 0.14f,
                    accentSize, accentSize, spec.accentColor, false));

            JSONObject heading = textLayer("Headline", spec.heading,
                    spec.width * 0.08f, spec.height * 0.56f, spec.width * 0.84f, spec.height * 0.16f,
                    Math.max(24f, minDim * 0.075f), spec.textColor, 1);
            layers.put(heading);

            JSONObject caption = textLayer("Caption", spec.caption,
                    spec.width * 0.10f, spec.height * 0.74f, spec.width * 0.80f, spec.height * 0.14f,
                    Math.max(18f, minDim * 0.042f), spec.textColor, 0);
            layers.put(caption);

            scene.put("layers", layers);
            return scene;
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    private static JSONObject shapeLayer(String title, String shape, float x, float y, float w, float h,
                                         int color, boolean canvasBackground) throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", UUID.randomUUID().toString());
        obj.put("type", "shape");
        obj.put("title", title);
        obj.put("shape", shape);
        obj.put("x", (double) x);
        obj.put("y", (double) y);
        obj.put("w", (double) w);
        obj.put("h", (double) h);
        obj.put("color", color);
        if (canvasBackground) obj.put("canvasBackground", true);
        return obj;
    }

    private static JSONObject textLayer(String title, String text, float x, float y, float w, float h,
                                        float fontSize, int color, int fontStyle) throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", UUID.randomUUID().toString());
        obj.put("type", "text");
        obj.put("title", title);
        obj.put("text", text);
        obj.put("x", (double) x);
        obj.put("y", (double) y);
        obj.put("w", (double) w);
        obj.put("h", (double) h);
        obj.put("fontSize", (double) fontSize);
        obj.put("color", color);
        obj.put("fontStyle", fontStyle);
        obj.put("alignment", "center");
        return obj;
    }
}
