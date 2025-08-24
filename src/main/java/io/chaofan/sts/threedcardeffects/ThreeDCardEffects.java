package io.chaofan.sts.threedcardeffects;

import basemod.*;
import basemod.interfaces.PostInitializeSubscriber;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.evacipated.cardcrawl.modthespire.lib.SpireConfig;
import com.evacipated.cardcrawl.modthespire.lib.SpireInitializer;
import com.megacrit.cardcrawl.cards.AbstractCard;
import com.megacrit.cardcrawl.cards.colorless.Madness;
import com.megacrit.cardcrawl.core.Settings;
import com.megacrit.cardcrawl.helpers.FontHelper;
import com.megacrit.cardcrawl.helpers.ImageMaster;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.util.function.Consumer;

@SpireInitializer
public class ThreeDCardEffects implements PostInitializeSubscriber {
    public static float floatingAmplitude = 1.5f;
    public static float pressingAmplitude = 1.5f;
    public static float rotatingSpeed = 1f;

    public static final String MOD_ID = "3dcardeffects";
    public static final Logger logger = LogManager.getLogger(ThreeDCardEffects.class.getName());
    private static SpireConfig config;

    public static void initialize() {
        BaseMod.subscribe(new ThreeDCardEffects());
    }

    @Override
    public void receivePostInitialize() {
        ModPanel settingsPanel = initSettings();
        BaseMod.registerModBadge(ImageMaster.WHITE_SQUARE_IMG, "Floating & Foil Cards", "Chaofan", "", settingsPanel);
    }


    private ModPanel initSettings() {
        if (config == null) {
            config = tryCreateConfig();
        }

        if (config != null) {
            floatingAmplitude = config.has("floatingAmplitude") ? config.getFloat("floatingAmplitude") : 1.5f;
            pressingAmplitude = config.has("pressingAmplitude") ? config.getFloat("pressingAmplitude") : 1.5f;
            rotatingSpeed = config.has("rotatingSpeed") ? config.getFloat("rotatingSpeed") : 1f;
        }

        ModPanel settingsPanel = new ModPanel();

        float yPos = 750f;
        AddSlider("Floating Amplitude", floatingAmplitude, 3.49f, "floatingAmplitude", (f) -> floatingAmplitude = f, yPos, settingsPanel);

        yPos -= 50f;
        AddSlider("Pressing Amplitude", pressingAmplitude, 3.49f, "pressingAmplitude", (f) -> pressingAmplitude = f, yPos, settingsPanel);

        yPos -= 50f;
        AddSlider("Rotating Speed", rotatingSpeed, 5f, "rotatingSpeed", (f) -> rotatingSpeed = f, yPos, settingsPanel);

        AbstractCard card = new Madness();
        card.current_x = card.target_x = Settings.WIDTH / 2f + 300f * Settings.scale;
        card.current_y = card.target_y = Settings.OPTION_Y;
        card.drawScale = card.targetDrawScale = 1.0f;
        CardUIElement previewCard = new CardUIElement(card);

        settingsPanel.addUIElement(previewCard);

        return settingsPanel;
    }

    private static void AddSlider(String labelText, float currentValue, float maxValue, String configKey, Consumer<Float> valueSetter, float yPos, ModPanel settingsPanel) {
        ModLabel floatingAmplitudeLabel = new ModLabel(
                labelText,
                400f,
                yPos - 16f,
                Settings.CREAM_COLOR,
                FontHelper.charDescFont,
                settingsPanel,
                (label) -> {}
        );

        ModSlider floatingAmplitudeSlider = new ModSlider(
                "",
                720.0f,
                yPos,
                maxValue,
                "",
                settingsPanel,
                (slider) -> {
                    float value = slider.value * maxValue;
                    valueSetter.accept(value);
                    if (config != null) {
                        config.setFloat(configKey, value);
                        trySaveConfig(config);
                    }
                }
        );

        float val = currentValue / maxValue;
        if (val > 1) val = 1;
        if (val < 0) val = 0;
        floatingAmplitudeSlider.setValue(val);

        settingsPanel.addUIElement(floatingAmplitudeLabel);
        settingsPanel.addUIElement(floatingAmplitudeSlider);
    }

    public static SpireConfig tryCreateConfig() {
        try {
            return new SpireConfig(MOD_ID, "Config");
        } catch (IOException e) {
            logger.warn(e);
            return null;
        }
    }

    private static void trySaveConfig(SpireConfig config) {
        try {
            config.save();
        } catch (IOException e) {
            logger.warn(e);
        }
    }

    private class CardUIElement implements IUIElement {
        private final AbstractCard card;

        public CardUIElement(AbstractCard card) {
            this.card = card;
        }

        @Override
        public void render(SpriteBatch sb) {
            card.render(sb);
        }

        @Override
        public void update() {
            card.update();
            card.updateHoverLogic();
            card.targetDrawScale = card.drawScale = 1f;
        }

        @Override
        public int renderLayer() {
            return 1;
        }

        @Override
        public int updateOrder() {
            return 1;
        }
    }
}
