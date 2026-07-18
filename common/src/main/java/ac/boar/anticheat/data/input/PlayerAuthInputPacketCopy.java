package ac.boar.anticheat.data.input;

import org.cloudburstmc.protocol.bedrock.packet.PlayerAuthInputPacket;

/**
 * Creates independent movement snapshots without retaining inventory transactions or block actions.
 */
public final class PlayerAuthInputPacketCopy {
    private PlayerAuthInputPacketCopy() {
    }

    public static PlayerAuthInputPacket copyMovement(PlayerAuthInputPacket source) {
        return copyMovementInto(source, new PlayerAuthInputPacket());
    }

    private static PlayerAuthInputPacket copyMovementInto(PlayerAuthInputPacket source, PlayerAuthInputPacket target) {
        target.setRotation(source.getRotation());
        target.setPosition(source.getPosition());
        target.setMotion(source.getMotion());
        target.setInputMode(source.getInputMode());
        target.setPlayMode(source.getPlayMode());
        target.setVrGazeDirection(source.getVrGazeDirection());
        target.setTick(source.getTick());
        target.setDelta(source.getDelta());
        target.setInputInteractionModel(source.getInputInteractionModel());
        target.setInteractRotation(source.getInteractRotation());
        target.setAnalogMoveVector(source.getAnalogMoveVector());
        target.setPredictedVehicle(source.getPredictedVehicle());
        target.setVehicleRotation(source.getVehicleRotation());
        target.setCameraOrientation(source.getCameraOrientation());
        target.setRawMoveVector(source.getRawMoveVector());

        target.getInputData().clear();
        target.getInputData().addAll(source.getInputData());
        return target;
    }
}
