package lap.workflow.metrics

import cats.effect.Sync
import cats.syntax.all._
import fs2._
import lap.domain.DriverId
import lap.metrics.{DriverMetrics, MetricsCalculator}

import scala.collection.mutable

object MetricsCalculationPipe {
  def pipe[F[_]: Sync](metricsCalculator: MetricsCalculator): Pipe[F, DriverMessage, DriverMetrics] = { in =>

    //mutable data is ok here, because it is isolated from any outside impact
    val state: mutable.HashMap[DriverId, DriverState] = new mutable.HashMap[DriverId, DriverState]()
    def getState(driver: DriverId): DriverState = state.getOrElseUpdate(driver, new DriverState)

    in.evalMap {
        case PitMsg(ps) =>
          val st = getState(ps.driver)
          st.pitLaps.add(ps.lapId)
          st.pitAgg.add(ps.pitSeconds)

          Option.empty[DriverMetrics].pure[F]

        case LapsMsg(dl) =>
          val st = getState(dl.driver)
          st.driverLaps = dl.some
          val metrics = metricsCalculator.calculate(dl.driver, st)

          state.remove(dl.driver)

          Option(metrics).pure[F]
      }
      .unNone
  }
}