package lap.workflow.output

import cats.Show
import cats.implicits.toShow
import lap.domain.{MetricType, RankedDriver, TopNResults}

object ShowInstances {
  implicit val showMetricType: Show[MetricType] =
    Show.show(_.label)

  implicit val showRankedDriver: Show[RankedDriver] =
    Show.show { rd =>
      s"Driver:${rd.driver} - Time:${formatDouble(rd.value)} sec"
    }

  implicit val showTopNResults: Show[TopNResults] =
    Show.show { res =>
      s"$nl=== Up to ${res.n} top results per category ===$nl" +
        MetricType.values.toVector
          .map { mt =>
            val entries = res.top.getOrElse(mt, Vector.empty)

            val lines =
              if (entries.isEmpty)
                Vector(s"  (no data)")
              else
                entries.zipWithIndex.map { case (rd, i) =>
                  s"  ${i + 1}. ${rd.show}"
                }

            mt.show + ":" + nl + lines.mkString(nl)
          }
          .mkString(nl + nl)
    }
}
