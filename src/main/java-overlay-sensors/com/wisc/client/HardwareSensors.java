package com.wisc.client;

import com.wisc.client.ui.HardwareReadout;
import java.util.function.Supplier;
import oshi.hardware.HardwareAbstractionLayer;

/** Uses the OSHI implementation supplied by the current Minecraft version. */
final class HardwareSensors implements HardwareReadout.Source {
    private final Supplier<HardwareAbstractionLayer> factory;
    private HardwareAbstractionLayer hardware;

    HardwareSensors(Supplier<HardwareAbstractionLayer> factory) { this.factory = factory; }

    @Override public HardwareReadout.Sample read(boolean temperature, boolean battery) {
        if (hardware == null) hardware = factory.get();
        double degrees = 0;
        if (temperature) {
            try {
                degrees = hardware.getSensors().getCpuTemperature();
            } catch (RuntimeException | LinkageError unavailable) {
                // Some platforms expose power sources but no thermal sensor.
            }
        }
        if (battery) {
            try {
                for (var power : hardware.getPowerSources()) {
                    double charge = power.getRemainingCapacityPercent();
                    if (charge >= 0 && charge <= 1) return new HardwareReadout.Sample(degrees, charge,
                            power.isCharging(), power.isPowerOnLine());
                }
            } catch (RuntimeException | LinkageError unavailable) {
                // Keep the temperature reading if the battery provider is unavailable.
            }
        }
        return new HardwareReadout.Sample(degrees, -1, false, false);
    }
}
