package lap.domain

final case class TopNResults(top: Map[MetricType, Vector[RankedDriver]], n: Int)

