package org.forescoop.ventus.data.remote.openmeteo

data class OpenMeteoModel(val id: String, val identifier: String, val name: String, val provider: String) {
    companion object {
        val catalog = listOf(
            OpenMeteoModel("9001", "gfs_seamless", "GFS", "NOAA NCEP"),
            OpenMeteoModel("9002", "ecmwf_ifs025", "ECMWF IFS", "ECMWF"),
            OpenMeteoModel("9003", "ecmwf_aifs025_single", "ECMWF AIFS", "ECMWF"),
            OpenMeteoModel("9004", "icon_seamless", "ICON", "DWD"),
            OpenMeteoModel("9005", "gem_seamless", "GEM", "Environment and Climate Change Canada"),
            OpenMeteoModel("9006", "meteofrance_seamless", "Météo-France", "Météo-France"),
            OpenMeteoModel("9007", "ukmo_seamless", "UK Met Office", "UK Met Office"),
            OpenMeteoModel("9008", "jma_seamless", "JMA", "Japan Meteorological Agency"),
        )

        val defaultModels = listOf("9001", "9002", "9004", "9005")

        fun model(id: String): OpenMeteoModel? = catalog.firstOrNull { it.id == id }

        fun byIdentifier(identifier: String): OpenMeteoModel? = catalog.firstOrNull { it.identifier == identifier }
    }
}
