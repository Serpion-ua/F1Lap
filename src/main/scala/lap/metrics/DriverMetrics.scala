package lap.metrics

import lap.domain.{DriverId, Time}

final case class DriverMetrics(
    driver: DriverId,
    avgLapTime: Option[Time],
    fastestLapTime: Option[Time],
    avgPitstopTime: Option[Time],
    fastestPitstopTime: Option[Time],
    avgPitstopLoss: Option[Time],
    smallestPitstopLoss: Option[Time]
)
