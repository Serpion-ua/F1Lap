package lap.workflow.sorting

import cats.effect.IO
import munit.CatsEffectSuite
import lap.domain._
import lap.metrics.DriverMetrics

final class MetricsTopNSuite extends CatsEffectSuite {

  test("MetricsTopN collects top N smallest values per metric and ignores None") {
    IO {
      val topN = new MetricsTopN(n = 2)

      val d1 = DriverMetrics(
        driver = "VER",
        avgLapTime = Some(90.5),
        fastestLapTime = Some(89.9),
        avgPitstopTime = None,
        fastestPitstopTime = None,
        avgPitstopLoss = Some(5.0),
        smallestPitstopLoss = Some(4.8)
      )

      val d2 = DriverMetrics(
        driver = "HAM",
        avgLapTime = Some(91.0),
        fastestLapTime = Some(90.1),
        avgPitstopTime = None,
        fastestPitstopTime = None,
        avgPitstopLoss = Some(4.9),
        smallestPitstopLoss = Some(4.7)
      )

      val d3 = DriverMetrics(
        driver = "NOR",
        avgLapTime = Some(89.8), // best avg lap
        fastestLapTime = None,   // ignored
        avgPitstopTime = None,
        fastestPitstopTime = None,
        avgPitstopLoss = None,
        smallestPitstopLoss = None
      )

      topN.addDriverMetric(d1)
      topN.addDriverMetric(d2)
      topN.addDriverMetric(d3)

      val res = topN.results

      assertEquals(
        res.top(MetricType.AvgLap),
        Vector(
          RankedDriver("NOR", 89.8),
          RankedDriver("VER", 90.5)
        )
      )

      assertEquals(
        res.top(MetricType.FastestLap),
        Vector(
          RankedDriver("VER", 89.9),
          RankedDriver("HAM", 90.1)
        )
      )

      assertEquals(
        res.top(MetricType.AvgPitLoss),
        Vector(
          RankedDriver("HAM", 4.9),
          RankedDriver("VER", 5.0)
        )
      )

      assertEquals(
        res.top(MetricType.SmallestPitLoss),
        Vector(
          RankedDriver("HAM", 4.7),
          RankedDriver("VER", 4.8)
        )
      )

      assert(res.top(MetricType.AvgPitstop).isEmpty)
      assert(res.top(MetricType.FastestPitstop).isEmpty)
    }
  }
}