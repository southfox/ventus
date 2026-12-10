import Ventus
import VentusOpenMeteo

public enum VentusProviders {
    public static func register() {
        ForecastProviderRegistry.register(OpenMeteoForecastService.option)
    }
}
