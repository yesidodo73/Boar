package ac.boar.anticheat.data.input;

import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.data.PlayerAuthInputData;
import org.cloudburstmc.protocol.bedrock.packet.PlayerAuthInputPacket;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerAuthInputPacketCopyTest {
    @Test
    void copiesMutableMovementFieldsIndependently() {
        PlayerAuthInputPacket source = packet(42, Vector3f.from(1, 2, 3));
        source.getInputData().add(PlayerAuthInputData.UP);

        PlayerAuthInputPacket copy = PlayerAuthInputPacketCopy.copyMovement(source);
        source.setPosition(Vector3f.from(9, 9, 9));
        source.getInputData().add(PlayerAuthInputData.DOWN);
        copy.getInputData().add(PlayerAuthInputData.LEFT);

        assertEquals(Vector3f.from(1, 2, 3), copy.getPosition());
        assertTrue(copy.getInputData().contains(PlayerAuthInputData.UP));
        assertFalse(copy.getInputData().contains(PlayerAuthInputData.DOWN));
        assertFalse(source.getInputData().contains(PlayerAuthInputData.LEFT));
    }

    static PlayerAuthInputPacket packet(long tick, Vector3f position) {
        PlayerAuthInputPacket packet = new PlayerAuthInputPacket();
        packet.setTick(tick);
        packet.setPosition(position);
        packet.setDelta(Vector3f.from(0.1f, 0, -0.1f));
        return packet;
    }
}
