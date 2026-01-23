package lap.workflow.metrics

import cats.effect.Sync
import cats.syntax.all._
import fs2._
import lap.domain.DriverId
import lap.metrics.{DriverMetrics, MetricsCalculator}
import org.typelevel.log4cats.Logger

import scala.collection.mutable

/**
 * Calculates metrics for each driver based on messages from the pipeline
 * Calculator assumes that all PitMsg are received first, and then all LapsMsg
 */
object MetricsCalculationPipe {
  def pipe[F[_]: Sync: Logger](metricsCalculator: MetricsCalculator): Pipe[F, DriverMessage, DriverMetrics] = { in =>
    //mutable data is ok here because it is isolated from any outside impact
    val state: mutable.HashMap[DriverId, DriverState] = new mutable.HashMap[DriverId, DriverState]()
    def getState(driver: DriverId): DriverState = state.getOrElseUpdate(driver, new DriverState)

    val processed =
    in.evalMap {
      case PitMsg(ps) =>
        val st = getState(ps.driver)
        val added = st.pitLaps.add(ps.lapId)
        if (added) st.pitAgg.add(ps.pitSeconds)

        val logMessage =
          if (added) {
            Logger[F].debug(s"Pit stop for driver ${ps.driver} at lap ${ps.lapId} added")
          } else {
            Logger[F].warn(
              s"Pit stop with value ${ps.pitSeconds} for driver ${ps.driver} at lap ${ps.lapId} skipped, found duplication"
            )
          }

        logMessage >>
          Option.empty[DriverMetrics].pure[F]

      case LapsMsg(dl) =>
        val st = getState(dl.driver)
        st.driverLaps = dl.some
        val metrics = metricsCalculator.calculate(dl.driver, st)

        state.remove(dl.driver)

        Logger[F].debug(s"Driver ${dl.driver} finished with ${dl.lapsSec.length} laps") >>
          Option(metrics).pure[F]
    }.unNone

    val flush =
      Stream
        .eval(Sync[F].delay(state.iterator))
        .flatMap(it => Stream.fromIterator(it, chunkSize = 64))
        .map { case (driverId, st) => metricsCalculator.calculate(driverId, st) }
        .onFinalize(Sync[F].delay(state.clear()))

    processed ++ flush
  }
}
