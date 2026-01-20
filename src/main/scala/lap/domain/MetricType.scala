package lap.domain

import enumeratum._

sealed trait MetricType extends EnumEntry {
  def label: String
}

object MetricType extends Enum[MetricType] {

  val values: IndexedSeq[MetricType] = findValues

  case object AvgLap          extends MetricType { val label = "Average lap time" }
  case object FastestLap      extends MetricType { val label = "Fastest lap time" }
  case object AvgPitstop      extends MetricType { val label = "Average pit stop time" }
  case object FastestPitstop  extends MetricType { val label = "Fastest pit stop time" }
  case object AvgPitLoss      extends MetricType { val label = "Average pit stop time loss" }
  case object SmallestPitLoss extends MetricType { val label = "Smallest pit stop time loss" }
}