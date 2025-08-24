package io.chaofan.sts.threedcardeffects.patches;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.evacipated.cardcrawl.modthespire.lib.SpireConfig;
import com.evacipated.cardcrawl.modthespire.lib.SpirePatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePostfixPatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePrefixPatch;
import com.megacrit.cardcrawl.cards.AbstractCard;
import com.megacrit.cardcrawl.core.CardCrawlGame;
import com.megacrit.cardcrawl.core.Settings;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.helpers.Hitbox;
import com.megacrit.cardcrawl.helpers.ImageMaster;
import com.megacrit.cardcrawl.helpers.MathHelper;
import com.megacrit.cardcrawl.helpers.input.InputHelper;
import com.megacrit.cardcrawl.screens.mainMenu.MainMenuScreen;
import io.chaofan.sts.threedcardeffects.ThreeDCardEffects;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.WeakHashMap;

public class AbstractCardPatch {
    private static class Images {
        private static final Texture NOISE = ImageMaster.loadImage("3dcardeffects/images/noise.png");
        private static final Texture HOLOGRAPHIC = ImageMaster.loadImage("3dcardeffects/images/holographic.png");
        private static final Texture SPECTRUM = ImageMaster.loadImage("3dcardeffects/images/spectrum.png");
        private static final ShaderProgram foilShader;
        private static final ShaderProgram foil2Shader;
        static {
            NOISE.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);
            HOLOGRAPHIC.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);
            SPECTRUM.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);
            foilShader = new ShaderProgram(Gdx.files.internal("3dcardeffects/shaders/common.vs"), Gdx.files.internal("3dcardeffects/shaders/foil.fs"));
            if (!foilShader.isCompiled()) {
                throw new RuntimeException("Shader compilation failed: " + foilShader.getLog());
            } else {
                System.out.println("Shader compiled: " + foilShader.getLog());
            }
            foil2Shader = new ShaderProgram(Gdx.files.internal("3dcardeffects/shaders/common.vs"), Gdx.files.internal("3dcardeffects/shaders/foil2.fs"));
            if (!foil2Shader.isCompiled()) {
                throw new RuntimeException("Shader compilation failed: " + foil2Shader.getLog());
            } else {
                System.out.println("Shader compiled: " + foilShader.getLog());
            }
        }
    }

    private static boolean foilCardsLoaded = false;
    private static final Set<String> foilCards = new HashSet<>();
    private static final Set<String> foil2Cards = new HashSet<>();
    private static final Set<String> holographicCards = new HashSet<>();
    private static final Set<String> negativeCards = new HashSet<>();

    private static final WeakHashMap<AbstractCard, Boolean> cardUpdateCalled = new WeakHashMap<>();
    private static final WeakHashMap<AbstractCard, Float> rotation = new WeakHashMap<>();
    private static final WeakHashMap<AbstractCard, Float> rotationPressure = new WeakHashMap<>();
    private static final WeakHashMap<AbstractCard, Float> lastX = new WeakHashMap<>();
    private static final WeakHashMap<AbstractCard, Float> currentAdditionalRotation = new WeakHashMap<>();
    private static final WeakHashMap<AbstractCard, Float> mousePressureAngle = new WeakHashMap<>();
    private static final WeakHashMap<AbstractCard, Float> mousePressure = new WeakHashMap<>();
    private static final WeakHashMap<AbstractCard, Vector2> noiseDiff = new WeakHashMap<>();

    private static final Matrix4 tmpMatrix = new Matrix4();
    private static final Matrix4 originalProjectionMatrix = new Matrix4();
    private static int originalProjectionMatrixStack = 0;

    private static final Vector3 normalVector = new Vector3();

    @SpirePatch(clz = AbstractCard.class, method = "update")
    public static class UpdatePatch {
        @SpirePrefixPatch
        public static void Prefix(AbstractCard instance) {
            cardUpdateCalled.put(instance, true);
            updateCardRotation(instance);

            if (CardCrawlGame.mode == CardCrawlGame.GameMode.CHAR_SELECT &&
                    CardCrawlGame.mainMenuScreen.screen == MainMenuScreen.CurScreen.CARD_LIBRARY &&
                    instance.hb.hovered && InputHelper.justClickedRight) {
                if (!foilCardsLoaded) {
                    loadFoilCardList();
                }
                if (foil2Cards.contains(instance.cardID)) {
                    foil2Cards.remove(instance.cardID);
                    holographicCards.add(instance.cardID);
                } else if (holographicCards.contains(instance.cardID)) {
                    holographicCards.remove(instance.cardID);
                    foilCards.add(instance.cardID);
                } else if (foilCards.contains(instance.cardID)) {
                    foilCards.remove(instance.cardID);
                    negativeCards.add(instance.cardID);
                } else if (negativeCards.contains(instance.cardID)) {
                    negativeCards.remove(instance.cardID);
                } else {
                    foil2Cards.add(instance.cardID);
                }
                saveFoilCardList();
            }
        }
    }

    private static void updateCardRotation(AbstractCard instance) {
        float r = rotation.getOrDefault(instance, (float) Math.random() * 360);
        Hitbox hb = instance.hb;
        boolean hovered = AbstractDungeon.player != null && AbstractDungeon.player.hand.contains(instance) ?
                InputHelper.mX > hb.x && InputHelper.mX < hb.x + hb.width && InputHelper.mY > hb.y && InputHelper.mY < hb.y + hb.height :
                hb.hovered;
        r += (hovered ? 72 : 36) * Gdx.graphics.getDeltaTime() * ThreeDCardEffects.rotatingSpeed;
        if (r >= 360) {
            r -= 360;
        }
        rotation.put(instance, r);
        rotationPressure.put(instance,
                MathHelper.mouseLerpSnap(rotationPressure.getOrDefault(instance, 0f),
                        (hovered ? 1 : 3) * Math.max(0, ThreeDCardEffects.floatingAmplitude - 0.5f)));

        float lx = lastX.getOrDefault(instance, instance.current_x);
        lastX.put(instance, instance.current_x);

        float targetAdditionalRotation;
        float cardAngleAbs = Math.abs(instance.angle);
        if (cardAngleAbs < 10) {
            float dx = (lx - instance.current_x) * 0.001f / Gdx.graphics.getDeltaTime();
            targetAdditionalRotation = Math.copySign(50 - 50 * (float) Math.exp(-dx * dx), dx);
            if (cardAngleAbs > 8) {
                targetAdditionalRotation *= (10 - cardAngleAbs) / 2;
            }
        } else {
            targetAdditionalRotation = 0;
        }

        float additionalRotation = currentAdditionalRotation.getOrDefault(instance, 0f);
        currentAdditionalRotation.put(instance, MathHelper.angleLerpSnap(additionalRotation, targetAdditionalRotation));

        float dy = InputHelper.mY - instance.current_y;
        float dx = InputHelper.mX - instance.current_x;
        float pressureAngle = dx == 0 && dy == 0 ? 0 : (MathUtils.atan2(dy, -dx) * MathUtils.radiansToDegrees - 90);
        float d = (dx * dx + dy * dy) * 0.001f;
        float p = 5 * (1 - (float) Math.exp(-d));
        float pressure = MathHelper.mouseLerpSnap(mousePressure.getOrDefault(instance, 0f), hovered ? p * Math.max(0, ThreeDCardEffects.pressingAmplitude - 0.5f) : 0);
        mousePressureAngle.put(instance, pressureAngle);
        mousePressure.put(instance, pressure);
    }

    @SpirePatch(clz = AbstractCard.class, method = "render", paramtypez = { SpriteBatch.class })
    @SpirePatch(clz = AbstractCard.class, method = "renderInLibrary", paramtypez = { SpriteBatch.class })
    @SpirePatch(cls = "basemod.helpers.CardModifierManager", method = "onRender", requiredModId = "basemod")
    @SpirePatch(cls = "com.evacipated.cardcrawl.mod.stslib.patches.ExtraIconsPatch$RenderPatch", method = "afterRender", requiredModId = "stslib")
    public static class RenderPatch {
        @SpirePrefixPatch
        public static void Prefix(AbstractCard instance, SpriteBatch sb) {
            if (!cardUpdateCalled.getOrDefault(instance, false)) {
                updateCardRotation(instance);
            }

            if (instance.isFlipped) {
                return;
            }

            float r = rotation.getOrDefault(instance, 0f);
            float additionalRotation = currentAdditionalRotation.getOrDefault(instance, 0f);

            float pressure = mousePressure.getOrDefault(instance, 0f);
            float pressureAngle = mousePressureAngle.getOrDefault(instance, 0f);

            if (originalProjectionMatrixStack == 0) {
                originalProjectionMatrix.set(sb.getProjectionMatrix());
            }
            originalProjectionMatrixStack++;


            tmpMatrix.idt();
            tmpMatrix.translate(instance.current_x, instance.current_y, 0f);
            tmpMatrix.rotate(0, 0, 1, -r + additionalRotation);
            tmpMatrix.rotate(1, 0, 0, rotationPressure.getOrDefault(instance, 0f));
            tmpMatrix.rotate(0, 0, 1, r);
            if (pressure != 0) {
                pressureAngle -= additionalRotation + instance.angle;
                tmpMatrix.rotate(0, 0, 1, -pressureAngle);
                tmpMatrix.rotate(1, 0, 0, -pressure);
                tmpMatrix.rotate(0, 0, 1, pressureAngle);
            }
            tmpMatrix.translate(-instance.current_x, -instance.current_y, 0f);

            normalVector.set(instance.current_x, instance.current_y, -1);
            normalVector.mul(tmpMatrix);
            normalVector.sub(instance.current_x, instance.current_y, 0);
            normalVector.nor();

            tmpMatrix.mulLeft(originalProjectionMatrix);
            tmpMatrix.trn(0, 0, 1);
            tmpMatrix.tra().scale(1, 1, 0.1f).tra();
            float zFactor = 1;
            tmpMatrix.val[3] += tmpMatrix.val[2] * zFactor;
            tmpMatrix.val[7] += tmpMatrix.val[6] * zFactor;
            tmpMatrix.val[11] += tmpMatrix.val[10] * zFactor;
            tmpMatrix.val[15] += tmpMatrix.val[14] * zFactor;
            sb.setProjectionMatrix(tmpMatrix);

            if (isFoil(instance)) {
                ShaderProgram shader = foil2Cards.contains(instance.cardID) ? Images.foil2Shader : Images.foilShader;
                sb.setShader(shader);
                shader.setUniformi("u_noise", 1);
                shader.setUniformi("u_spectrum", 2);
                shader.setUniformf("u_normal", normalVector);
                shader.setUniformf("u_screenSize", Settings.WIDTH, Settings.HEIGHT);
                shader.setUniformf("u_cardPosition", instance.current_x, instance.current_y);
                if (negativeCards.contains(instance.cardID)) {
                    shader.setUniformf("u_spectrumAlpha", 0.15f);
                    shader.setUniformf("u_negativeFactor", 1);
                } else {
                    shader.setUniformf("u_spectrumAlpha", 0.26f);
                    shader.setUniformf("u_negativeFactor", 0);
                }
                if (holographicCards.contains(instance.cardID)) {
                    Images.HOLOGRAPHIC.bind(1);
                    shader.setUniformf("u_cardScale", instance.drawScale * 67 * 1.732f * 0.5f, instance.drawScale * 67);
                } else {
                    Images.NOISE.bind(1);
                    if (foil2Cards.contains(instance.cardID)) {
                        shader.setUniformf("u_cardScale", instance.drawScale * 1.5f, instance.drawScale * 1.5f);
                    } else {
                        shader.setUniformf("u_cardScale", instance.drawScale * 1000, instance.drawScale * 1000);
                    }
                }
                Images.SPECTRUM.bind(2);
                Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
                Vector2 nDiff = noiseDiff.get(instance);
                if (nDiff == null) {
                    nDiff = new Vector2(MathUtils.random(), MathUtils.random());
                    noiseDiff.put(instance, nDiff);
                }
                shader.setUniformf("u_noiseDiff", nDiff);
            }
        }

        @SpirePostfixPatch
        public static void Postfix(AbstractCard instance, SpriteBatch sb) {
            if (instance.isFlipped) {
                return;
            }

            if (originalProjectionMatrixStack > 0) {
                originalProjectionMatrixStack--;
                if (originalProjectionMatrixStack == 0) {
                    sb.setProjectionMatrix(originalProjectionMatrix);
                    sb.setShader(null);
                }
            }
        }
    }

    private static boolean isFoil(AbstractCard card) {
        if (!foilCardsLoaded) {
            loadFoilCardList();
        }
        return foilCards.contains(card.cardID) || holographicCards.contains(card.cardID) ||
                negativeCards.contains(card.cardID) || foil2Cards.contains(card.cardID);
    }

    private static void saveFoilCardList() {
        try {
            SpireConfig config = new SpireConfig("3dcardeffects", "FoilCards");
            config.setString("foilCards", String.join(",", foilCards));
            config.setString("holographicCards", String.join(",", holographicCards));
            config.setString("negativeCards", String.join(",", negativeCards));
            config.setString("foil2Cards", String.join(",", foil2Cards));
            config.save();
        } catch (Exception ignored) {
        }
    }

    public static void loadFoilCardList() {
        foilCardsLoaded = true;
        try {
            SpireConfig config = new SpireConfig("3dcardeffects", "FoilCards");
            loadSet(config, "foilCards", foilCards);
            loadSet(config, "holographicCards", holographicCards);
            loadSet(config, "negativeCards", negativeCards);
            loadSet(config, "foil2Cards", foil2Cards);
        } catch (Exception ignored) {
        }
    }

    private static void loadSet(SpireConfig config, String foilCards, Set<String> foilCards1) {
        String foilCardsString = config.getString(foilCards);
        if (foilCardsString != null) {
            String[] cards = foilCardsString.split(",");
            foilCards1.addAll(Arrays.asList(cards));
        }
    }
}
