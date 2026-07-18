package ac.boar.anticheat.data.input;

import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.packet.PlayerAuthInputPacket;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MovementPacketContextTest {
    @Test
    void tracksDroppedPacket() {
        MovementPacketContext context = new MovementPacketContext();
        PlayerAuthInputPacket packet = PlayerAuthInputPacketCopyTest.packet(7, Vector3f.from(4, 5, 6));

        context.begin(packet);
        context.markDropped();

        assertEquals(MovementPacketContext.State.DROPPED, context.stateFor(packet));
    }

    @Test
    void doesNotReuseContextForAnotherTick() {
        MovementPacketContext context = new MovementPacketContext();
        PlayerAuthInputPacket first = PlayerAuthInputPacketCopyTest.packet(7, Vector3f.ZERO);
        PlayerAuthInputPacket next = PlayerAuthInputPacketCopyTest.packet(8, Vector3f.ONE);

        context.begin(first);
        context.markValidated();

        assertEquals(MovementPacketContext.State.VALIDATED, context.stateFor(first));
        assertEquals(MovementPacketContext.State.IDLE, context.stateFor(next));

        context.clear();
        assertEquals(MovementPacketContext.State.IDLE, context.stateFor(first));
    }

    @Test
    void finishesPlayerTickAtMostOnce() {
        MovementPacketContext context = new MovementPacketContext();
        PlayerAuthInputPacket packet = PlayerAuthInputPacketCopyTest.packet(7, Vector3f.ZERO);
        AtomicInteger calls = new AtomicInteger();

        context.begin(packet);
        context.finishPlayerTick(calls::incrementAndGet);
        assertEquals(0, calls.get());

        context.markPlayerTickStarted();
        context.finishPlayerTick(calls::incrementAndGet);
        context.finishPlayerTick(calls::incrementAndGet);

        assertEquals(1, calls.get());
    }

    @Test
    void rejectsOverlappingPackets() {
        MovementPacketContext context = new MovementPacketContext();
        PlayerAuthInputPacket first = PlayerAuthInputPacketCopyTest.packet(7, Vector3f.ZERO);
        PlayerAuthInputPacket next = PlayerAuthInputPacketCopyTest.packet(8, Vector3f.ONE);

        context.begin(first);

        assertThrows(IllegalStateException.class, () -> context.begin(next));
        assertEquals(MovementPacketContext.State.PROCESSING, context.stateFor(first));
    }

    @Test
    void rejectsASecondFinalState() {
        MovementPacketContext context = new MovementPacketContext();
        PlayerAuthInputPacket packet = PlayerAuthInputPacketCopyTest.packet(7, Vector3f.ZERO);

        context.begin(packet);
        context.markValidated();

        assertThrows(IllegalStateException.class, context::markDropped);
        assertEquals(MovementPacketContext.State.VALIDATED, context.stateFor(packet));
    }
}
