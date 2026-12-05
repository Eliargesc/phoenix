// Description: IO real del shooter: dos Kraken X60 (TalonFX) en rodillos independientes
//              y el sensor TOF de Playing With Fusion.
// Authors: LamBot 3478
// Notes: Los rodillos de abajo y de arriba NO estan acoplados, asi que cada motor tiene su
//        propio control de velocidad (no hay lider/seguidor). Los dos reciben la misma meta.

package frc.robot.subsystems.shooter;

import com.ctre.phoenix6.BaseStatusSignal;
import com.ctre.phoenix6.CANBus;
import com.ctre.phoenix6.StatusCode;
import com.ctre.phoenix6.StatusSignal;
import com.ctre.phoenix6.configs.TalonFXConfiguration;
import com.ctre.phoenix6.controls.NeutralOut;
import com.ctre.phoenix6.controls.VelocityVoltage;
import com.ctre.phoenix6.hardware.TalonFX;
import com.ctre.phoenix6.signals.InvertedValue;
import com.ctre.phoenix6.signals.NeutralModeValue;
import edu.wpi.first.units.measure.AngularVelocity;
import edu.wpi.first.units.measure.Current;
import edu.wpi.first.wpilibj.DriverStation;
import frc.robot.Constants.ShooterConstants;

public class ShooterIOCTRE implements ShooterIO {

    // Phoenix trabaja en rotaciones por segundo (rps), nosotros en RPM
    private static final double kSecondsPerMinute = 60.0;

    // Los constructores con String estan obsoletos en Phoenix 26: se usa un objeto CANBus
    private static final CANBus kBus = new CANBus(ShooterConstants.kCanBus);

    private final TalonFX rollerA = new TalonFX(ShooterConstants.kRollerAId, kBus);
    private final TalonFX rollerB = new TalonFX(ShooterConstants.kRollerBId, kBus);
    // Sensor TOF de Playing With Fusion. Se crea en RobotContainer (siempre, en el robot real)
    // para poder verlo en Elastic aunque el shooter use todavia la IO simulada.
    private final TofSensor tof;

    // Se crean una sola vez y se reutilizan: asi no se genera basura cada ciclo
    private final VelocityVoltage velocityRequest = new VelocityVoltage(0.0);
    private final NeutralOut neutralRequest = new NeutralOut();

    // Senales de lectura (Phoenix las actualiza con refreshAll)
    private final StatusSignal<AngularVelocity> rollerAVelocity = rollerA.getVelocity();
    private final StatusSignal<AngularVelocity> rollerBVelocity = rollerB.getVelocity();
    private final StatusSignal<Current> rollerACurrent = rollerA.getStatorCurrent();
    private final StatusSignal<Current> rollerBCurrent = rollerB.getStatorCurrent();
    // Arreglo creado una sola vez: refreshAll lo recibe cada ciclo sin crear objetos nuevos
    private final BaseStatusSignal[] allSignals =
            {rollerAVelocity, rollerBVelocity, rollerACurrent, rollerBCurrent};

    public ShooterIOCTRE(TofSensor tof) {
        this.tof = tof;
        if (ShooterConstants.kStatorCurrentLimitAmps <= 0.0) {
            DriverStation.reportError(
                    "Shooter: limite de corriente sin calibrar: el shooter no se movera", false);
        }
        // Cada rodillo con su propia inversion; el resto de la configuracion es igual
        applyConfig(rollerA, ShooterConstants.kRollerAInverted, "A (ID " + ShooterConstants.kRollerAId + ")");
        applyConfig(rollerB, ShooterConstants.kRollerBInverted, "B (ID " + ShooterConstants.kRollerBId + ")");
    }

    // La configuracion se aplica una sola vez, en el constructor
    private static void applyConfig(TalonFX motor, boolean inverted, String name) {
        TalonFXConfiguration config = new TalonFXConfiguration();
        // Freno o coast segun kBrakeMode (decidido: coast, el motor gira libre al soltar)
        config.MotorOutput.NeutralMode = ShooterConstants.kBrakeMode
                ? NeutralModeValue.Brake
                : NeutralModeValue.Coast;
        config.MotorOutput.Inverted = inverted
                ? InvertedValue.Clockwise_Positive
                : InvertedValue.CounterClockwise_Positive;
        // Limite de corriente del estator: protege el motor y el mecanismo
        config.CurrentLimits.StatorCurrentLimitEnable = true;
        config.CurrentLimits.StatorCurrentLimit = ShooterConstants.kStatorCurrentLimitAmps;
        // Ganancias del control de velocidad (slot 0), ya en unidades de Phoenix (rps)
        config.Slot0.kP = ShooterConstants.kPVoltsPerRps;
        config.Slot0.kI = ShooterConstants.kIVoltsPerRotation;
        config.Slot0.kD = ShooterConstants.kDVoltsPerRpsPerSec;
        config.Slot0.kS = ShooterConstants.kSVolts;
        config.Slot0.kV = ShooterConstants.kVVoltsPerRps;

        StatusCode status = motor.getConfigurator().apply(config);
        if (!status.isOK()) {
            DriverStation.reportError(
                    "Shooter: no se pudo configurar el rodillo " + name + ": " + status.getDescription(), false);
        }
    }

    // Lee todo el hardware una vez por ciclo
    @Override
    public void updateInputs(ShooterIOInputs inputs) {
        BaseStatusSignal.refreshAll(allSignals);

        inputs.rollerAVelocityRpm = rollerAVelocity.getValueAsDouble() * kSecondsPerMinute;
        inputs.rollerBVelocityRpm = rollerBVelocity.getValueAsDouble() * kSecondsPerMinute;
        // Para detectar atasco basta con que UNO de los rodillos se esfuerce de mas
        inputs.statorCurrentAmps = Math.max(
                Math.abs(rollerACurrent.getValueAsDouble()),
                Math.abs(rollerBCurrent.getValueAsDouble()));
        inputs.tofDistanceMm = tof.getDistanceMm();
        // "Conectado" = el sensor reporta la medicion como valida. Si no ve nada o mide mal,
        // la logica lo trata como sensor invalido (comportamiento seguro).
        inputs.tofConnected = tof.isValid();
    }

    @Override
    public void setVelocityRpm(double rpm) {
        // Sin reduccion: RPM del motor = RPM del rodillo. Misma meta para los dos.
        velocityRequest.withVelocity(rpm / kSecondsPerMinute);
        rollerA.setControl(velocityRequest);
        rollerB.setControl(velocityRequest);
    }

    @Override
    public void stop() {
        // Los dos rodillos a neutral (Coast: giran libres hasta detenerse)
        rollerA.setControl(neutralRequest);
        rollerB.setControl(neutralRequest);
    }
}
