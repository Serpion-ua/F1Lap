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

  def offer(rd: RankedDriver): Unit = {
    if (n <= 0) return
    if (pq.size < n) pq.enqueue(rd)
    else if (ordMaxByValue.compare(pq.head, rd) > 0) {
      pq.dequeue()
      pq.enqueue(rd)
    }
  }

  def resultAsc: Vector[RankedDriver] =
    pq.clone().dequeueAll.reverse.toVector
}