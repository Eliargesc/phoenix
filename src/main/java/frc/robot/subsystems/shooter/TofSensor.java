// Description: Sensor de distancia Time of Flight de Playing With Fusion. Publica la distancia
//              en el dashboard (Elastic) en cada ciclo, este calibrado o no el shooter.
// Authors: LamBot 3478
// Notes: El ID CAN se cambia desde el navegador con el codigo corriendo en la RIO:
//        http://172.22.11.2:5812 (USB) o http://roborio-3478-frc.local:5812.
//        El sensor de PWF solo funciona en el bus CAN de la RIO (no en CANivore).

package frc.robot.subsystems.shooter;

import com.playingwithfusion.TimeOfFlight;
import com.playingwithfusion.TimeOfFlight.RangingMode;

import edu.wpi.first.wpilibj.smartdashboard.SmartDashboard;
import edu.wpi.first.wpilibj2.command.SubsystemBase;

public class TofSensor extends SubsystemBase {

    // Tiempo entre mediciones en ms (PWF acepta 24 a 1000)  [SUGERIDO]
    private static final double kSampleTimeMs = 24.0;

    private final TimeOfFlight tof;

    public TofSensor(int canId) {
        tof = new TimeOfFlight(canId);
        // Short: mide hasta ~1.3 m y es el modo mas estable con luz ambiental  [SUGERIDO]
        tof.setRangingMode(RangingMode.Short, kSampleTimeMs);
    }

    // Distancia en milimetros (PWF ya la entrega en mm)
    public double getDistanceMm() {
        return tof.getRange();
    }

    // True si el sensor dice que la ultima medicion es buena. Ojo: PWF no tiene isConnected();
    // si se desconecta el cable, la ultima lectura puede quedarse congelada.
    public boolean isValid() {
        return tof.isRangeValid();
    }

    // Corre siempre (tambien deshabilitado): asi se ve la distancia en Elastic para calibrar
    @Override
    public void periodic() {
        SmartDashboard.putNumber("TOF/Distancia (mm)", getDistanceMm());
        SmartDashboard.putBoolean("TOF/Medicion valida", isValid());
        SmartDashboard.putString("TOF/Estado", tof.getStatus().name());
    }
}
