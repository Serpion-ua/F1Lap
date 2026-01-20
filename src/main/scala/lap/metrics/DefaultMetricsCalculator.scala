package lap.metrics

import lap.domain.{DriverId, DriverLaps, Time}
import lap.workflow.metrics.DriverState

import scala.collection.mutable

object DefaultMetricsCalculator extends MetricsCalculator {

  override def calculate(driverId: DriverId, driverState: DriverState): DriverMetrics = {
    val pitAvg: Option[Time] = driverState.pitAgg.getAvg
    val pitMin: Option[Time] = driverState.pitAgg.getMin
    val pitLaps: mutable.BitSet = driverState.pitLaps

    def emptyWithPits: DriverMetrics =
      DriverMetrics(
        driver = driverId,
        avgLapTime = None,
        fastestLapTime = None,
        avgPitstopTime = pitAvg,
        fastestPitstopTime = pitMin,
        avgPitstopLoss = None,
        smallestPitstopLoss = None
      )

    driverState.driverLaps match {
      case None => emptyWithPits

      case Some(DriverLaps(_, laps)) if laps.isEmpty => emptyWithPits

      case Some(driverLaps) =>
        val (avgLap, fastestLap) = driverLaps.avgAndMin()

        val (baselineNonPitOpt, _) = driverLaps.avgAndMin(pitLaps)

        val (avgPitstopLossOpt, smallestPitstopLossOpt) =
          baselineNonPitOpt.fold((Option.empty[Time], Option.empty[Time]))(b =>
            calculatePitstopLoss(b, pitLaps, driverLaps.lapsSec)
          )

        DriverMetrics(
          driver = driverId,
          avgLapTime = avgLap,
          fastestLapTime = fastestLap,
          avgPitstopTime = pitAvg,
          fastestPitstopTime = pitMin,
          avgPitstopLoss = avgPitstopLossOpt,
          smallestPitstopLoss = smallestPitstopLossOpt
        )
    }
  }

  private def calculatePitstopLoss(
      baselineNonPit: Time,
      pitLaps: mutable.BitSet,
      laps: Vector[Time]
  ): (Option[Time], Option[Time]) = {
    var lossSum = BigDecimal(0.0)
    var lossCount = 0L
    var lossMin = Double.PositiveInfinity

    for (pitLap <- pitLaps) { // pitLap is 1-based lapId
      val pitIdx = pitLap - 1
      val outIdx = pitLap // lap (k + 1)

      // ignore pit on last lap
      if (pitIdx >= 0 && outIdx < laps.length) {
        val pitLapTime = laps(pitIdx)
        val outLapTime = laps(outIdx)

        val loss = (pitLapTime - baselineNonPit) + (outLapTime - baselineNonPit)

        lossSum += BigDecimal(loss)
        lossCount += 1
        if (loss < lossMin) lossMin = loss
      }
    }

    if (lossCount == 0L)
      (None, None)
    else
      (Some((lossSum / lossCount.toDouble).doubleValue), Some(lossMin))
  }
}
