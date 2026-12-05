// Description: Interfaz de la capa IO del shooter (separa la logica del hardware).
// Authors: LamBot 3478

package frc.robot.subsystems.shooter;

public interface ShooterIO {

    // Lecturas del hardware, se llenan cada ciclo
    class ShooterIOInputs {
        public double rollerAVelocityRpm = 0.0;  // Kraken ID 6, positivo = pieza sube
        public double rollerBVelocityRpm = 0.0;  // Kraken ID 7, positivo = pieza sube
        public double statorCurrentAmps = 0.0;   // la mayor de los dos motores
        public double tofDistanceMm = 0.0;
        public boolean tofConnected = false;
    }

    // Lee el hardware y llena inputs
    void updateInputs(ShooterIOInputs inputs);

    // Velocidad objetivo de los dos rodillos. Positivo = la pieza sube
    void setVelocityRpm(double rpm);

    // Salida neutral (0)
    void stop();
}
