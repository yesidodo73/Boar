package ac.boar.anticheat.data.input;

import org.cloudburstmc.protocol.bedrock.packet.PlayerAuthInputPacket;

/**
 * Tracks one inbound movement packet across Boar's prediction and post-processing listeners.
 */
public final class MovementPacketContext {
    public enum State {
        IDLE,
        PROCESSING,
        VALIDATED,
        BYPASSED,
        DROPPED
    }

    private long tick = Long.MIN_VALUE;
    private State state = State.IDLE;
    private PlayerAuthInputPacket original;
    private boolean playerTickStarted;
    private boolean playerTickFinished;

    public void begin(PlayerAuthInputPacket packet) {
        if (this.state != State.IDLE) {
            throw new IllegalStateException("Previous movement packet is not finalized");
        }
        this.tick = packet.getTick();
        this.original = PlayerAuthInputPacketCopy.copyMovement(packet);
        this.playerTickStarted = false;
        this.playerTickFinished = false;
        this.state = State.PROCESSING;
    }

    public void markPlayerTickStarted() {
        if (this.state != State.PROCESSING) {
            throw new IllegalStateException("Movement packet is not being processed");
        }
        this.playerTickStarted = true;
    }

    public void finishPlayerTick(Runnable finisher) {
        if (!this.playerTickStarted || this.playerTickFinished) {
            return;
        }

        // Mark first so an exception in postTick cannot make recovery run it twice.
        this.playerTickFinished = true;
        finisher.run();
    }

    public void markValidated() {
        this.transition(State.VALIDATED);
    }

    public void markBypassed() {
        this.transition(State.BYPASSED);
    }

    public void markDropped() {
        this.transition(State.DROPPED);
    }

    public State stateFor(PlayerAuthInputPacket packet) {
        return this.tick == packet.getTick() ? this.state : State.IDLE;
    }

    public PlayerAuthInputPacket originalCopy(PlayerAuthInputPacket packet) {
        if (this.tick != packet.getTick() || this.original == null) {
            return null;
        }
        return PlayerAuthInputPacketCopy.copyMovement(this.original);
    }

    public void clear() {
        this.tick = Long.MIN_VALUE;
        this.original = null;
        this.playerTickStarted = false;
        this.playerTickFinished = false;
        this.state = State.IDLE;
    }

    private void transition(State target) {
        if (this.state != State.PROCESSING) {
            throw new IllegalStateException("Movement packet is not being processed");
        }
        this.state = target;
    }
}
