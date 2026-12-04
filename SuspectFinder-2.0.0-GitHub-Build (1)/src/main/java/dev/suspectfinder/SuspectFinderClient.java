package dev.suspectfinder;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.lwjgl.glfw.GLFW;

import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SuspectFinderClient implements ClientModInitializer {
    private static final int SCAN_RADIUS = 6; // scans only chunks already loaded by the client
    private static final int MIN_SCORE = 12;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type SAVED_TYPE = new TypeToken<Map<String, Finding>>() {}.getType();

    private final Map<String, Finding> saved = new LinkedHashMap<>();
    private Path saveFile;
    private KeyMapping scanKey;
    private KeyMapping listKey;

    @Override
    public void onInitializeClient() {
        scanKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.suspectfinder.scan", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_O, "category.suspectfinder"));
        listKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.suspectfinder.saved", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_P, "category.suspectfinder"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (scanKey.consumeClick()) scanLoadedChunks(client);
            while (listKey.consumeClick()) showSaved(client);
        });
    }

    private void ensureFile() {
        if (saveFile != null) return;
        try {
            Path dir = Minecraft.getInstance().gameDirectory.toPath()
                    .resolve("config").resolve("suspectfinder");
            Files.createDirectories(dir);
            saveFile = dir.resolve("findings.json");
            if (Files.exists(saveFile)) {
                try (Reader reader = Files.newBufferedReader(saveFile)) {
                    Map<String, Finding> loaded = GSON.fromJson(reader, SAVED_TYPE);
                    if (loaded != null) saved.putAll(loaded);
                }
            }
        } catch (Exception e) {
            saveFile = null;
        }
    }

    private void persist() {
        ensureFile();
        if (saveFile == null) return;
        try (Writer writer = Files.newBufferedWriter(saveFile)) {
            GSON.toJson(saved, writer);
        } catch (Exception ignored) { }
    }

    private void scanLoadedChunks(Minecraft client) {
        if (client.level == null || client.player == null) return;
        ensureFile();

        int centerX = client.player.chunkPosition().x;
        int centerZ = client.player.chunkPosition().z;
        List<Finding> results = new ArrayList<>();

        for (int dx = -SCAN_RADIUS; dx <= SCAN_RADIUS; dx++) {
            for (int dz = -SCAN_RADIUS; dz <= SCAN_RADIUS; dz++) {
                int cx = centerX + dx;
                int cz = centerZ + dz;

                // false: never request or force-load chunks from the server.
                LevelChunk chunk = client.level.getChunkSource()
                        .getChunk(cx, cz, ChunkStatus.FULL, false);
                if (chunk == null) continue;

                int containers = 0;
                int utility = 0;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    String id = BuiltInRegistries.BLOCK_ENTITY_TYPE
                            .getKey(be.getType()).toString().toLowerCase();

                    if (id.contains("chest") || id.contains("barrel")
                            || id.contains("shulker")) {
                        containers++;
                    } else if (id.contains("furnace") || id.contains("smoker")
                            || id.contains("blast_furnace") || id.contains("hopper")
                            || id.contains("brewing_stand")) {
                        utility++;
                    }
                }

                // Heuristic only: dense storage/utility blocks may be ordinary public builds.
                int score = containers * 8 + utility * 2;
                if (score >= MIN_SCORE) {
                    String key = cx + "," + cz;
                    Finding old = saved.get(key);
                    Finding finding = new Finding(cx, cz, score, containers, utility,
                            System.currentTimeMillis(),
                            old == null ? 1 : old.visits + 1);
                    saved.put(key, finding);
                    results.add(finding);
                }
            }
        }

        persist();
        results.sort(Comparator.comparingInt(Finding::score).reversed());

        client.player.displayClientMessage(Component.literal(
                "§5[SuspectFinder] §fEscaneo terminado. Indicios: §d" + results.size()
                        + " §7| guardados: " + saved.size()), false);

        for (int i = 0; i < Math.min(10, results.size()); i++) {
            Finding f = results.get(i);
            client.player.displayClientMessage(Component.literal(
                    "§d#" + (i + 1) + " §fChunk " + f.chunkX + ", " + f.chunkZ
                            + " §7| score §d" + f.score
                            + " §7| contenedores " + f.containers
                            + " §7| utilidades " + f.utility), false);
        }
        if (results.isEmpty()) {
            client.player.displayClientMessage(Component.literal(
                    "§7No se encontraron indicios suficientes en chunks cargados."), false);
        }
    }

    private void showSaved(Minecraft client) {
        if (client.player == null) return;
        ensureFile();
        client.player.displayClientMessage(Component.literal(
                "§5[SuspectFinder] §fHallazgos guardados: §d" + saved.size()), false);
        saved.values().stream()
                .sorted(Comparator.comparingInt(Finding::score).reversed())
                .limit(12)
                .forEach(f -> client.player.displayClientMessage(Component.literal(
                        "§dChunk " + f.chunkX + ", " + f.chunkZ
                                + " §7| score §d" + f.score
                                + " §7| visitas " + f.visits), false));
    }

    private record Finding(int chunkX, int chunkZ, int score, int containers,
                           int utility, long lastSeen, int visits) { }
}
