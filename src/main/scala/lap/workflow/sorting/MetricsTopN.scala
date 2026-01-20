package lap.workflow.sorting

import lap.domain.{DriverId, MetricType, RankedDriver, Time, TopNResults}
import lap.metrics.DriverMetrics

final class MetricsTopN(n: Int) {

  private val metricTypeToTopN: Map[MetricType, TopNSmallest] =
    MetricType.values.map(mt => mt -> new TopNSmallest(n)).toMap

  private def addOpt(mt: MetricType, driver: DriverId, t: Option[Time]): Unit =
    t.foreach(v => metricTypeToTopN(mt).offer(RankedDriver(driver, v)))

  def addDriverMetric(m: DriverMetrics): Unit = {
    addOpt(MetricType.AvgLap, m.driver, m.avgLapTime)
    addOpt(MetricType.FastestLap, m.driver, m.fastestLapTime)
    addOpt(MetricType.AvgPitstop, m.driver, m.avgPitstopTime)
    addOpt(MetricType.FastestPitstop, m.driver, m.fastestPitstopTime)
    addOpt(MetricType.AvgPitLoss, m.driver, m.avgPitstopLoss)
    addOpt(MetricType.SmallestPitLoss, m.driver, m.smallestPitstopLoss)
  }

  def results: TopNResults = TopNResults(metricTypeToTopN.view.mapValues(_.resultAsc).toMap, n)
}