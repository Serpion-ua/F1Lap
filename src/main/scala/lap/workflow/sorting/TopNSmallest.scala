package lap.workflow.sorting

import lap.domain.{DriverId, RankedDriver, Time}

import scala.collection.mutable

final class TopNSmallest(n: Int) {

  private implicit val ordMaxByValue: Ordering[RankedDriver] =
    Ordering.by[RankedDriver, (Time, DriverId)] { rd =>
      (rd.value, rd.driver) //ordering shall be deterministic
    }

  private val pq: mutable.PriorityQueue[RankedDriver] =
    mutable.PriorityQueue.empty[RankedDriver](ordMaxByValue)

  private def rightDriverBetter(left: RankedDriver, right: RankedDriver): Boolean =
    ordMaxByValue.compare(left, right) > 0

  def offer(rd: RankedDriver): Unit = {
    if (n <= 0) {
      ()
    } else {
      if (pq.size < n) {
        pq.enqueue(rd)
      } else if (rightDriverBetter(pq.head, rd)) {
        pq.dequeue()
        pq.enqueue(rd)
      }
    }
  }

  def resultAsc: Vector[RankedDriver] =
    pq.clone().dequeueAll.reverse.toVector
}
