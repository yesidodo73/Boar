package ac.boar.anticheat.ack.types;

import ac.boar.anticheat.ack.Acknowledgment;

/**
 * Invalidates collision data for a chunk that Boar could not decode reliably.
 */
public record ChunkInvalidateAck(int chunkX, int chunkZ) implements Acknowledgment {
}
