package lap.workflow.sorting

import cats.syntax.all._
import cats.effect.Sync
import fs2.Stream
import lap.domain.TopNResults
import lap.metrics.DriverMetrics

object MetricsConsumer {
  def buildTopNResults[F[_]: Sync](in: Stream[F, DriverMetrics], n: Int): F[TopNResults] =
    in.compile.fold(new MetricsTopN(n)) { (acc, dm) =>
      acc.addDriverMetric(dm)
      acc
    }.map(_.results)

  implicit class MetricsConsumerOps[F[_]: Sync](in: Stream[F, DriverMetrics]) {
    def buildTopNResults(n: Int): F[TopNResults] = MetricsConsumer.buildTopNResults(in, n)
  }
}

