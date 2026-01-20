package lap.domain

import scala.collection.mutable

final case class DriverLaps(driver: DriverId, lapsSec: Vector[Time]) {

  def avgAndMin(excludeLapIds: mutable.BitSet = mutable.BitSet.empty): (Option[Time], Option[Time]) = {
    var sum = BigDecimal(0.0)
    var count = 0L
    var min = Double.PositiveInfinity

    for (i <- lapsSec.indices) {
      val lapId = i + 1 // convert to 1-based
      if (!excludeLapIds.contains(lapId)) {
        val t = lapsSec(i)
        sum += BigDecimal(t)
        count += 1
        if (t < min) min = t
      }
    }

    if (count == 0L)
      (None, None)
    else
      (Some((sum / count.toDouble).doubleValue), Some(min))
  }
}
