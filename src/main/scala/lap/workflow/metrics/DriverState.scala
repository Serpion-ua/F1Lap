package lap.workflow.metrics

import lap.domain.DriverLaps
import lap.metrics.SumCountMin

import scala.collection.mutable

final class DriverState {
  val pitLaps: mutable.BitSet = mutable.BitSet.empty
  val pitAgg: SumCountMin = new SumCountMin()
  var driverLaps: Option[DriverLaps] = None
}