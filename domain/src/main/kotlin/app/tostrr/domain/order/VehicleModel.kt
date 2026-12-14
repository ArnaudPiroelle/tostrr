package app.tostrr.domain.order

/** The car ordered, read from Tesla's model code (or the order's `MT…` option); [UNKNOWN] when neither says. */
enum class VehicleModel { MODEL_3, MODEL_Y, MODEL_S, MODEL_X, CYBERTRUCK, UNKNOWN }
