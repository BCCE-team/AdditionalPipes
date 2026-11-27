package buildcraft.additionalpipes.platform.chunk;

import buildcraft.additionalpipes.AdditionalPipes;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.IdentityHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

/** Session-scoped, AP-owned tickets. Do not touch vanilla /forceload or BCCE Quarry tickets.
 * The upstream AP chunk-loader block is not implemented yet; no persistent owners are restored. */
public final class PlatformChunkTickets {
    private static final Map<ServerLevel, Map<ChunkPos, Set<BlockPos>>> OWNERS = new IdentityHashMap<>();
    private static TicketType type;
    private static final int RADIUS = 2; // entity-ticking ticket level 31
    private PlatformChunkTickets() { }
    public static void init() {
        if (type != null) return;
        type = Registry.register(BuiltInRegistries.TICKET_TYPE,
            Identifier.fromNamespaceAndPath(AdditionalPipes.MOD_ID, "chunk_loader"),
            new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION | TicketType.FLAG_KEEP_DIMENSION_ACTIVE));
    }
    public static void forceChunk(ServerLevel level, BlockPos owner, ChunkPos chunk, boolean add) {
        if (add) {
            Map<ChunkPos, Set<BlockPos>> chunks = OWNERS.computeIfAbsent(level, key -> new HashMap<>());
            Set<BlockPos> refs = chunks.computeIfAbsent(chunk, key -> new HashSet<>());
            if (refs.add(owner.immutable()) && refs.size() == 1) level.getChunkSource().addTicketWithRadius(type, chunk, RADIUS);
            return;
        }
        Map<ChunkPos, Set<BlockPos>> chunks = OWNERS.get(level);
        if (chunks == null) return;
        Set<BlockPos> refs = chunks.get(chunk);
        if (refs == null || !refs.remove(owner) || !refs.isEmpty()) return;
        level.getChunkSource().removeTicketWithRadius(type, chunk, RADIUS);
        chunks.remove(chunk);
        if (chunks.isEmpty()) OWNERS.remove(level);
    }
}
