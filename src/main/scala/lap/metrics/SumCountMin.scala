package lap.metrics

final class SumCountMin() {
  private var sum: BigDecimal = 0.0 //BigDecimal in case of big amount of data
  private var count: Long = 0L
  private var min: Double = Double.PositiveInfinity

  def add(x: Double): Unit = {
    sum += x
    count += 1
    if (x < min) min = x
  }

  def getMin: Option[Double] = if (count == 0) None else Some(min)

  //average shall fit into the double, so conversion shall be safe here
  def getAvg: Option[Double] = if (count == 0) None else Some((sum / count.toDouble).doubleValue)
}
