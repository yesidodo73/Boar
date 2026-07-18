package ac.boar.anticheat.packets.input;

import ac.boar.anticheat.Boar;
import ac.boar.anticheat.data.input.MovementPacketContext;
import ac.boar.anticheat.data.input.PlayerAuthInputPacketCopy;
import ac.boar.anticheat.data.input.TickData;
import ac.boar.anticheat.packets.input.legacy.LegacyAuthInputPackets;
import ac.boar.anticheat.player.BoarPlayer;
import ac.boar.protocol.api.CloudburstPacketEvent;
import ac.boar.protocol.api.PacketListener;
import org.cloudburstmc.protocol.bedrock.packet.PlayerAuthInputPacket;

public class PostAuthInputPackets implements PacketListener {
    @Override
    public void onPacketReceived(final CloudburstPacketEvent event) {
        final BoarPlayer player = event.getPlayer();

        if (event.getPacket() instanceof PlayerAuthInputPacket packet) {
            MovementPacketContext context = player.getMovementPacketContext();
            try {
                if (event.isCancelled()) {
                    return;
                }

                MovementPacketContext.State state = context.stateFor(packet);
                if (state == MovementPacketContext.State.DROPPED) {
                    event.setCancelled(true);
                    return;
                }

                if (state == MovementPacketContext.State.PROCESSING || state == MovementPacketContext.State.IDLE) {
                    event.setCancelled(true);
                    Boar.error("Movement prediction did not complete for " + player.getSession().name()
                            + " at tick " + packet.getTick() + "; input blocked and session disconnected");
                    if (state == MovementPacketContext.State.PROCESSING) {
                        context.markDropped();
                        context.finishPlayerTick(player::postTick);
                    }
                    player.kick("Movement validation failed.");
                    return;
                }

                PlayerAuthInputPacket historyPacket = context.originalCopy(packet);
                if (historyPacket == null) {
                    historyPacket = PlayerAuthInputPacketCopy.copyMovement(packet);
                }
                player.getTeleportUtil().getAuthInputHistory().put(packet.getTick(), new TickData(
                        historyPacket,
                        player.getFlagTracker().cloneFlags(),
                        player.cloneAttributes(),
                        player.dimensions
                ));

                if (player.vehicleData != null && player.getEntity().vehicle() == null) {
                    event.setCancelled(true);
                }

                if (state == MovementPacketContext.State.VALIDATED) {
                    packet.setPosition(player.position.add(0, player.getYOffset(), 0).toVector3f());
                    LegacyAuthInputPackets.correctInputData(player, packet);
                }

                // If the player is teleporting, no packet should pass through until the client acknowledges it.
                if (player.getTeleportUtil().isHardTeleporting()) {
                    event.setCancelled(true);
                    return;
                }
                if (player.getTeleportUtil().isTeleporting()) {
                    return;
                }

                if (player.tickSinceBlockResync > 0) {
                    player.tickSinceBlockResync--;
                }
                player.getTeleportUtil().pollRewindHistory();
            } catch (Throwable throwable) {
                event.setCancelled(true);
                Boar.error("Failed to finalize movement input for " + player.getSession().name()
                        + " at tick " + packet.getTick() + "; input blocked", throwable);
                if (!player.isClosed()) {
                    player.kick("Movement validation failed.");
                }
            } finally {
                player.dirtyRiptide = false;
                player.thisTickSpinAttack = false;
                player.thisTickOnGroundSpinAttack = false;
                player.doingInventoryAction = false;
                player.hasDepthStrider = false;
                player.nearBamboo = false;
                context.clear();
            }
        }
    }
}
