// Description: Arma subsistemas, controles, selector de autonomo y validaciones.
// Authors: LamBot 3478

package frc.robot;

import java.util.List;

import edu.wpi.first.wpilibj.DriverStation;
import edu.wpi.first.wpilibj.RobotBase;
import edu.wpi.first.wpilibj.smartdashboard.SendableChooser;
import edu.wpi.first.wpilibj.smartdashboard.SmartDashboard;
import edu.wpi.first.wpilibj2.command.Command;
import edu.wpi.first.wpilibj2.command.button.CommandXboxController;
import frc.robot.Constants.AutoConstants;
import frc.robot.Constants.DriveConstants;
import frc.robot.Constants.OperatorConstants;
import frc.robot.Constants.ShooterConstants;
import frc.robot.commands.Autos;
import frc.robot.subsystems.Subsistema1;
import frc.robot.subsystems.drive.DriveIOCTRE;
import frc.robot.subsystems.drive.DriveIOSim;
import frc.robot.subsystems.drive.DriveSubsystem;
import frc.robot.subsystems.shooter.ShooterIO;
import frc.robot.subsystems.shooter.ShooterIOCTRE;
import frc.robot.subsystems.shooter.ShooterIOSim;
import frc.robot.subsystems.shooter.ShooterSubsystem;
import frc.robot.subsystems.shooter.TofSensor;
import frc.robot.util.AllianceSelector;

public class RobotContainer {

    private final DriveSubsystem drive;
    private final ShooterSubsystem shooter;
    // Sensor TOF: solo existe en el robot real (null en simulacion)
    private final TofSensor tof;
    // Listo para el reto: aun sin hardware
    @SuppressWarnings("unused")
    private final Subsistema1 subsistema1 = new Subsistema1();
    private final AllianceSelector alliance = new AllianceSelector();

    private final CommandXboxController driver =
            new CommandXboxController(OperatorConstants.kDriverControllerPort);

    private final SendableChooser<Command> autoChooser = new SendableChooser<>();

    // Valida la configuracion, publica el selector y conecta controles
    public RobotContainer() {
        List<String> problems = DriveConstants.validate();
        List<String> blocking = DriveConstants.blockingErrors();
        for (String problem : problems) {
            if (blocking.contains(problem)) {
                DriverStation.reportError(problem, false);
            } else {
                DriverStation.reportWarning(problem, false);
            }
        }
        if (!blocking.isEmpty()) {
            DriverStation.reportError("chasis deshabilitado: corrige los IDs en Constants", false);
        }
        // En simulacion no hay controladores CAN. Con IDs invalidos tampoco es seguro
        // hablarles: usamos la IO falsa y el chasis queda deshabilitado
        boolean useFakeIo = RobotBase.isSimulation() || DriveConstants.hasBlockingErrors();
        drive = new DriveSubsystem(useFakeIo ? new DriveIOSim() : new DriveIOCTRE());

        // Shooter: los errores bloqueantes se reportan como error; lo que falta calibrar,
        // como aviso. Mientras falte algo usamos la IO falsa: el shooter real no se mueve.
        List<String> shooterErrors = ShooterConstants.blockingErrors();
        for (String error : shooterErrors) {
            DriverStation.reportError(error, false);
        }
        List<String> shooterPending = ShooterConstants.uncalibrated();
        if (!shooterPending.isEmpty()) {
            DriverStation.reportWarning(
                    "shooter deshabilitado hasta calibrar: " + String.join(", ", shooterPending)
                    + ". Mientras tanto el robot usa el shooter simulado. Calibra con Phoenix Tuner X "
                    + "(gira los motores desde Control, lee la distancia del TOF en Elastic (TOF/Distancia (mm)) y valida "
                    + "ahi la inversion, con el robot sobre bloques y un mentor presente) y luego "
                    + "copia los valores en ShooterConstants", false);
        }
        // El TOF se crea siempre en el robot real, aunque el shooter no este calibrado: solo
        // lee, no mueve nada, y asi se puede ver su distancia en Elastic y cambiarle el ID
        // desde http://172.22.11.2:5812
        tof = RobotBase.isSimulation() ? null : new TofSensor(ShooterConstants.kTofId);
        boolean shooterReady = ShooterConstants.isReadyForHardware();
        ShooterIO shooterIo = ShooterConstants.useRealIo(RobotBase.isSimulation(), shooterReady)
                ? new ShooterIOCTRE(tof) : new ShooterIOSim();
        shooter = new ShooterSubsystem(shooterIo);
        SmartDashboard.putBoolean("Shooter/ListoParaHardware", shooterReady);

        // Config/OK mira el chasis y los errores bloqueantes del shooter. Lo pendiente de
        // calibrar del shooter NO lo baja: seria false todo el tiempo hasta calibrar.
        SmartDashboard.putBoolean("Config/OK", problems.isEmpty() && shooterErrors.isEmpty());

        autoChooser.setDefaultOption(AutoConstants.kDoNothingName, Autos.doNothing(drive));
        autoChooser.addOption(AutoConstants.kForwardName, Autos.forwardForTime(drive));
        SmartDashboard.putData("Autonomo/Selector", autoChooser);

        configureBindings();
    }

    // Controles: stick izquierdo avance, derecho giro, boton de modo lento (kSlowModeButton)
    private void configureBindings() {
        drive.setDefaultCommand(drive.teleopDriveCommand(
                driver::getLeftY, driver::getRightX, driver.button(OperatorConstants.kSlowModeButton)));

        // Un solo driver. Shooter en el mismo control: gatillo derecho = recoger,
        // gatillo izquierdo = disparar, RB = pase, B = escupir. No chocan con el manejo
        // (sticks y LB).
        // Ojo: en modo Test habilitado el driver tambien puede mover el shooter (util en
        // los pits, con supervision). En autonomo no: ahi solo mandan los comandos de Autos.
        shooter.setDefaultCommand(shooter.teleopCommand(
                () -> driver.getRightTriggerAxis() > ShooterConstants.kTriggerThreshold,
                () -> driver.getLeftTriggerAxis() > ShooterConstants.kTriggerThreshold,
                () -> driver.getHID().getBButton(),
                () -> driver.getHID().getRightBumperButton()));

        // TODO (reto): mas bindings en el control del driver, por ejemplo:
        // driver.a().whileTrue(subsistema1.algunComando());
    }

    // Autonomo elegido en el dashboard; si no hay, no hace nada
    public Command getAutonomousCommand() {
        Command selected = autoChooser.getSelected();
        return selected != null ? selected : Autos.doNothing(drive);
    }

    // Se llama cada ciclo desde Robot
    public void periodic() {
        alliance.periodic();
    }
}
