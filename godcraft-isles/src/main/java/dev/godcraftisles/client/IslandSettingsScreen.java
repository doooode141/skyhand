package dev.godcraftisles.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.Noises;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;


public final class IslandSettingsScreen extends Screen {
    private static final int[] DIAMETERS = {1000, 1500, 2200, 3000, 4000, 5500, 7000};
    private static final double[] DENSITIES = {-0.28, -0.18, -0.10, -0.02, 0.08};
    private static final double[] HEIGHTS = {0.65, 0.9, 1.15, 1.45, 1.8};
    private static final int[] SEA_LEVELS = {44, 52, 60, 63, 68, 74, 82};
    private static final double[] TEMPERATURES = {-0.4, -0.2, 0.0, 0.2, 0.4};
    private static final double[] HUMIDITIES = {-0.4, -0.2, 0.0, 0.2, 0.4};
    private static final double[] MOUNTAININESS = {0.0, 0.04, 0.08, 0.14, 0.20};

    private static int diameterIndex = 2;
    private static int densityIndex = 2;
    private static int heightIndex = 2;
    private static int seaLevelIndex = 3;
    private static int temperatureIndex = 2;
    private static int humidityIndex = 2;
    private static int mountainIndex = 2;

    private final CreateWorldScreen parent;
    private EditBox seedField;
    private String applyMessage = "Choose a noise world type, then apply your island profile.";

    public IslandSettingsScreen(CreateWorldScreen parent) {
        super(Component.literal("Godcraft Isles — Island Settings"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        super.init();
        int left = this.width / 2 - 172;
        int right = this.width / 2 + 8;
        int top = 66;
        int row = 34;
        int buttonWidth = 164;

        addCycleButton(left, top, buttonWidth, "Island diameter (target)",
                () -> DIAMETERS[diameterIndex] + " blocks",
                () -> diameterIndex = (diameterIndex + 1) % DIAMETERS.length);

        addCycleButton(right, top, buttonWidth, "Island density",
                () -> densityLabel(),
                () -> densityIndex = (densityIndex + 1) % DENSITIES.length);

        addCycleButton(left, top + row, buttonWidth, "Terrain height",
                () -> heightLabel(),
                () -> heightIndex = (heightIndex + 1) % HEIGHTS.length);

        addCycleButton(right, top + row, buttonWidth, "Sea level",
                () -> Integer.toString(SEA_LEVELS[seaLevelIndex]),
                () -> seaLevelIndex = (seaLevelIndex + 1) % SEA_LEVELS.length);

        addCycleButton(left, top + row * 2, buttonWidth, "Temperature",
                () -> temperatureLabel(),
                () -> temperatureIndex = (temperatureIndex + 1) % TEMPERATURES.length);

        addCycleButton(right, top + row * 2, buttonWidth, "Humidity",
                () -> humidityLabel(),
                () -> humidityIndex = (humidityIndex + 1) % HUMIDITIES.length);

        addCycleButton(right, top + row * 3, buttonWidth, "Mountain relief",
                () -> mountainLabel(),
                () -> mountainIndex = (mountainIndex + 1) % MOUNTAININESS.length);

        this.seedField = new EditBox(this.font, this.width / 2 - 172, top + row * 4 + 16,
                344, 20, Component.literal("World seed"));
        this.seedField.setMaxLength(64);
        this.seedField.setValue(this.parent.getUiState().getSeed());
        this.addRenderableWidget(this.seedField);

        this.addRenderableWidget(Button.builder(Component.literal("Back"), button -> onClose())
                .bounds(this.width / 2 - 172, this.height - 42, 110, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Apply island settings"),
                        button -> applySettings())
                .bounds(this.width / 2 - 54, this.height - 42, 226, 20).build());
    }

    private void addCycleButton(int x, int y, int width, String name,
                                java.util.function.Supplier<String> value,
                                Runnable cycle) {
        Button button = Button.builder(Component.literal(name + ": " + value.get()), pressed -> {
            cycle.run();
            pressed.setMessage(Component.literal(name + ": " + value.get()));
        }).bounds(x, y, width, 24).build();
        this.addRenderableWidget(button);
    }

    private static String densityLabel() {
        return switch (densityIndex) {
            case 0 -> "Very sparse";
            case 1 -> "Sparse";
            case 2 -> "Balanced";
            case 3 -> "Many islands";
            default -> "Island chains";
        };
    }

    private static String heightLabel() {
        return switch (heightIndex) {
            case 0 -> "Low";
            case 1 -> "Rolling";
            case 2 -> "High";
            case 3 -> "Mountainous";
            default -> "Extreme";
        };
    }

    private static String temperatureLabel() {
        return switch (temperatureIndex) {
            case 0 -> "Very cold";
            case 1 -> "Cool";
            case 2 -> "Temperate";
            case 3 -> "Warm";
            default -> "Hot";
        };
    }

    private static String mountainLabel() {
        return switch (mountainIndex) {
            case 0 -> "Soft hills";
            case 1 -> "Rolling peaks";
            case 2 -> "Rugged";
            case 3 -> "High mountains";
            default -> "Alpine";
        };
    }

    private static String humidityLabel() {
        return switch (humidityIndex) {
            case 0 -> "Very dry";
            case 1 -> "Dry";
            case 2 -> "Normal";
            case 3 -> "Humid";
            default -> "Tropical";
        };
    }

    private void applySettings() {
        String seed = this.seedField.getValue().trim();
        this.parent.getUiState().setSeed(seed);

        try {
            final int diameter = DIAMETERS[diameterIndex];
            final double density = DENSITIES[densityIndex];
            final double height = HEIGHTS[heightIndex];
            final int seaLevel = SEA_LEVELS[seaLevelIndex];
            final double temperature = TEMPERATURES[temperatureIndex];
            final double humidity = HUMIDITIES[humidityIndex];
            final double mountaininess = MOUNTAININESS[mountainIndex];

            this.parent.getUiState().updateDimensions((registries, dimensions) -> {
                if (!(dimensions.overworld() instanceof NoiseBasedChunkGenerator generator)) {
                    throw new IllegalStateException("The selected world type does not use noise terrain.");
                }

                NoiseGeneratorSettings oldSettings = generator.generatorSettings().value();
                NoiseRouter oldRouter = oldSettings.noiseRouter();

                double xzScale = 0.11 * (2200.0 / diameter);
                var continentalness = registries.lookupOrThrow(Registries.NOISE)
                        .getOrThrow(Noises.CONTINENTALNESS);
                var sampledContinents = DensityFunctions.noise(continentalness, xzScale, 0.0);
                var newContinents = DensityFunctions.add(sampledContinents,
                        DensityFunctions.constant((float) density));

                // Replace the old continentalness contribution in the terrain field.
                var continentDelta = DensityFunctions.sub(newContinents, oldRouter.continents());
                var scaledLandmass = DensityFunctions.mul(continentDelta,
                        DensityFunctions.constant((float) height));
                var mountainRelief = DensityFunctions.mul(oldRouter.ridges(),
                        DensityFunctions.constant((float) mountaininess));
                var terrainAdjustment = DensityFunctions.add(scaledLandmass, mountainRelief);
                var newFinalDensity = DensityFunctions.add(oldRouter.finalDensity(), terrainAdjustment);

                NoiseRouter newRouter = new NoiseRouter(
                        DensityFunctions.add(oldRouter.temperature(), DensityFunctions.constant((float) temperature)),
                        DensityFunctions.add(oldRouter.vegetation(), DensityFunctions.constant((float) humidity)),
                        newContinents,
                        oldRouter.erosion(),
                        oldRouter.depth(),
                        oldRouter.ridges(),
                        oldRouter.chunkSurfaceLevel(),
                        newFinalDensity
                );

                NoiseGeneratorSettings newSettings = new NoiseGeneratorSettings(
                        oldSettings.noiseSettings(),
                        oldSettings.defaultBlock(),
                        oldSettings.defaultFluid(),
                        newRouter,
                        oldSettings.materialRule(),
                        oldSettings.spawnTarget(),
                        seaLevel,
                        oldSettings.disableMobGeneration(),
                        oldSettings.aquifers(),
                        oldSettings.useLegacyRandomSource(),
                        oldSettings.debugFunctions()
                );

                return dimensions.replaceOverworldGenerator(registries,
                        new NoiseBasedChunkGenerator(generator.getBiomeSource(), Holder.direct(newSettings)));
            });

            this.minecraft.gui.setScreen(this.parent);
        } catch (RuntimeException exception) {
            this.applyMessage = "Choose a noise world type first; island settings were not applied.";
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(this.font, this.title, this.width / 2, 22, 0xFFFFFFFF);
        graphics.centeredText(this.font,
                "Island scale, land amount, sea level, climate and mountain relief",
                this.width / 2, 40, 0xFFCCCCCC);
        graphics.text(this.font, "World seed (this becomes Minecraft's actual world seed):",
                this.width / 2 - 172, 203, 0xFFFFFFFF);
        graphics.text(this.font, this.applyMessage, this.width / 2 - 172,
                this.height - 62, 0xFFFFD27A);
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.parent);
    }
}
