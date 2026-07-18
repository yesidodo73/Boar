package ac.boar.anticheat.packets.input;

import ac.boar.anticheat.Boar;
import ac.boar.anticheat.ack.types.DimensionSwitchAck;
import ac.boar.anticheat.check.impl.reach.Reach;
import ac.boar.anticheat.check.impl.timer.Timer;
import ac.boar.anticheat.packets.input.legacy.LegacyAuthInputPackets;
import ac.boar.anticheat.packets.input.teleport.TeleportHandler;
import ac.boar.anticheat.player.BoarPlayer;
import ac.boar.anticheat.prediction.PredictionRunner;
import ac.boar.anticheat.teleport.data.RewindData;
import ac.boar.anticheat.teleport.data.TeleportData;
import ac.boar.anticheat.util.Dimension;
import ac.boar.anticheat.util.DimensionUtil;
import ac.boar.anticheat.util.math.Vec3;
import ac.boar.protocol.api.CloudburstPacketEvent;
import ac.boar.protocol.api.PacketListener;
import org.cloudburstmc.protocol.bedrock.packet.ChangeDimensionPacket;
import org.cloudburstmc.protocol.bedrock.packet.CorrectPlayerMovePredictionPacket;
import org.cloudburstmc.protocol.bedrock.packet.MovePlayerPacket;
import org.cloudburstmc.protocol.bedrock.packet.PlayerAuthInputPacket;

public class AuthInputPackets extends TeleportHandler implements PacketListener {

    @Override
    public void onPacketReceived(final CloudburstPacketEvent event) {
        if (event.isCancelled()) {
            return;
        }

        final BoarPlayer player = event.getPlayer();
        if (!(event.getPacket() instanceof PlayerAuthInputPacket packet)) {
            return;
        }

        player.getMovementPacketContext().begin(packet);

        player.sinceLoadingScreen++;

        // -------------------------------------------------------------------------
        // Timer check start here.
        final long claimedTick = packet.getTick();

        if (claimedTick < 0) { // Impossible, no way this can happen.
            event.setCancelled(true);
            player.getMovementPacketContext().markDropped();
            player.kick("Impossible tick id=" + claimedTick);
            return;
        }

        player.tick = claimedTick;
        player.sinceAuthInput = System.currentTimeMillis();

        final Timer timer = (Timer) player.getCheckHolder().get(Timer.class);
        if (timer != null && timer.isInvalid()) {
            event.setCancelled(true);
            player.getMovementPacketContext().markDropped();
            Boar.debug("[movement-debug] cancelled auth-input reason=timer tick=" + player.tick + " packetTick=" + packet.getTick() + " pos=" + packet.getPosition() + " delta=" + packet.getDelta(), Boar.DebugMessage.WARNING);
            return;
        }

        // Timer check end here.
        // -------------------------------------------------------------------------

        if (!player.getTeleportUtil().isTeleporting()) {
            final Vec3 targetPosition = new Vec3(packet.getPosition().down(player.getYOffset()));
            player.insideUnloadedChunk = player.isCollisionRegionUnloaded()
                    || player.isCollisionRegionUnloadedAt(targetPosition);
            if (player.insideUnloadedChunk) {
                rejectMovement(event, player, "incomplete-collision-region");
                return;
            }
        }
        player.insideUnloadedChunk = false;

        if (player.serverBreakBlockValidator != null) {
            player.serverBreakBlockValidator.handle(packet);
        }

        LegacyAuthInputPackets.processAuthInput(player, packet, true);
        LegacyAuthInputPackets.updateUnvalidatedPosition(player, packet);

        final Reach reach = (Reach) player.getCheckHolder().get(Reach.class);
        if (reach != null) { // null when the Reach check is disabled via disabled-checks - don't NPE.
            reach.pollQueuedHits();
        }

        player.getMovementPacketContext().markPlayerTickStarted();
        player.tick();

        if (player.vehicleData != null) { // TODO: Vehicle prediction.
            bypassPrediction(player, "vehicle");
            return;
        }

        if (player.getEntity().bedPosition() != null) {
            holdTrustedPosition(player, "sleeping");
            return;
        }

        if (player.getTeleportUtil().isTeleporting()) {
            if (!this.processQueuedTeleports(player, packet)) {
                rejectMovement(event, player, "rewind-history-unavailable");
                return;
            }
        } else {
            if (player.isMovementExempted()) {
                bypassPrediction(player, "movement-exempt");
                return;
            } else {
                if ((!player.inLoadingScreen && player.sinceLoadingScreen >= 2)
                        || player.unvalidatedTickEnd.lengthSquared() > 0) {
                    new PredictionRunner(player).run();
                } else {
                    player.velocity = Vec3.ZERO.clone();
                }
            }
        }

        player.insideUnloadedChunk = false;
        LegacyAuthInputPackets.doPostPrediction(player);
        player.getMovementPacketContext().markValidated();
    }

    private static void bypassPrediction(BoarPlayer player, String reason) {
        LegacyAuthInputPackets.rebaseToUnvalidatedMovement(player);
        LegacyAuthInputPackets.doPostBypass(player);
        Boar.debug("[movement-debug] bypassed prediction reason=" + reason + " tick=" + player.tick
                + " pos=" + player.unvalidatedPosition, Boar.DebugMessage.INFO);
        player.getMovementPacketContext().markBypassed();
    }

    private static void holdTrustedPosition(BoarPlayer player, String reason) {
        LegacyAuthInputPackets.doPostBypass(player);
        Boar.debug("[movement-debug] held trusted position reason=" + reason + " tick=" + player.tick
                + " pos=" + player.position, Boar.DebugMessage.INFO);
        player.getMovementPacketContext().markValidated();
    }

    private static void rejectMovement(CloudburstPacketEvent event, BoarPlayer player, String reason) {
        event.setCancelled(true);
        player.getMovementPacketContext().markDropped();
        player.getMovementPacketContext().finishPlayerTick(player::postTick);

        if (!player.getTeleportUtil().isTeleporting()) {
            player.getTeleportUtil().teleport(player.position.up(player.getYOffset()));
        }

        Boar.debug("[movement-debug] rejected movement reason=" + reason + " tick=" + player.tick
                + " trustedPos=" + player.position + " receivedPos=" + player.unvalidatedPosition,
                Boar.DebugMessage.WARNING);
    }

    @Override
    public void onPacketSend(CloudburstPacketEvent event) {
        final BoarPlayer player = event.getPlayer();

        if (event.getPacket() instanceof ChangeDimensionPacket packet) {
            int dimensionId = packet.getDimension();
            final Dimension dimension = DimensionUtil.dimensionFromId(dimensionId);

            player.queueAcknowledgment(new DimensionSwitchAck(dimension, packet.getLoadingScreenId()));
        }

        if (event.getPacket() instanceof MovePlayerPacket packet) {
            if (packet.getMode() == MovePlayerPacket.Mode.HEAD_ROTATION) {
                return;
            }

            if (player.runtimeEntityId != packet.getRuntimeEntityId()) {
                return;
            }

            // I think... there is some interpolation or some kind of smoothing when we use NORMAL?
            // Well it's a pain in the ass the support it, so just send teleport....
            if (packet.getMode() == MovePlayerPacket.Mode.NORMAL) {
                packet.setMode(MovePlayerPacket.Mode.TELEPORT);
            }

            player.getTeleportUtil().queue(new TeleportData(new Vec3(packet.getPosition())));
        }

        if (event.getPacket() instanceof CorrectPlayerMovePredictionPacket packet) {
            player.getTeleportUtil().queue(new RewindData(packet.getTick(), new Vec3(packet.getPosition()), new Vec3(packet.getDelta()), packet.isOnGround()));
        }
    }
}
