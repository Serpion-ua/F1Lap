package lap.workflow.sorting

import cats.effect.IO
import lap.domain.RankedDriver
import munit.CatsEffectSuite

final class TopNSmallestSuite extends CatsEffectSuite {

  test("TopNSmallest: n <= 0 produces empty result") {
    IO {
      val top0 = new TopNSmallest(0)
      top0.offer(RankedDriver("A", 1.0))
      assertEquals(top0.resultAsc, Vector.empty)

      val topNeg = new TopNSmallest(-5)
      topNeg.offer(RankedDriver("A", 1.0))
      assertEquals(topNeg.resultAsc, Vector.empty)
    }
  }

  test("TopNSmallest: keeps N smallest values and returns ascending") {
    IO {
      val top = new TopNSmallest(3)

      top.offer(RankedDriver("D", 4.0))
      top.offer(RankedDriver("B", 2.0))
      top.offer(RankedDriver("E", 5.0))
      top.offer(RankedDriver("A", 1.0))
      top.offer(RankedDriver("C", 3.0))

      assertEquals(
        top.resultAsc,
        Vector(
          RankedDriver("A", 1.0),
          RankedDriver("B", 2.0),
          RankedDriver("C", 3.0)
        )
      )
    }
  }

  test("TopNSmallest: deterministic tie-breaking by driverId for equal values") {
    IO {
      val top = new TopNSmallest(3)

      top.offer(RankedDriver("ZED", 10.0))
      top.offer(RankedDriver("ALB", 10.0))
      top.offer(RankedDriver("NOR", 10.0))
      top.offer(RankedDriver("HAM", 10.0))

      //keep lexicographically smallest driver IDs
      assertEquals(
        top.resultAsc,
        Vector(
          RankedDriver("ALB", 10.0),
          RankedDriver("HAM", 10.0),
          RankedDriver("NOR", 10.0)
        )
      )
    }
  }

  test("TopNSmallest: output is deterministic regardless of insertion order") {
    IO {
      val data = Vector(
        RankedDriver("ZED", 10.0),
        RankedDriver("ALB", 10.0),
        RankedDriver("NOR", 10.0),
        RankedDriver("HAM", 10.0),
        RankedDriver("BOT", 9.0),
        RankedDriver("RIC", 11.0)
      )

      val top1 = new TopNSmallest(4)
      data.foreach(top1.offer)

      val top2 = new TopNSmallest(4)
      data.reverse.foreach(top2.offer)

      val expected = Vector(
        RankedDriver("BOT", 9.0),
        RankedDriver("ALB", 10.0),
        RankedDriver("HAM", 10.0),
        RankedDriver("NOR", 10.0)
      )

      assertEquals(top1.resultAsc, expected)
      assertEquals(top2.resultAsc, expected)
    }
  }

  test("TopNSmallest: does not replace head on exact tie, i.e. ties must NOT evict existing elements") {
    IO {
      val top = new TopNSmallest(2)

      top.offer(RankedDriver("B", 1.0))
      top.offer(RankedDriver("C", 1.0))
      top.offer(RankedDriver("Z", 1.0))

      assertEquals(
        top.resultAsc,
        Vector(
          RankedDriver("B", 1.0),
          RankedDriver("C", 1.0)
        )
      )
    }
  }
}
