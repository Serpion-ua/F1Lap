package lap.domain

import munit.CatsEffectSuite

import scala.collection.mutable

class DriverLapsSuite extends CatsEffectSuite {

  test("avgAndMin: computes avg and min over all laps when exclude is empty") {
    val dl = DriverLaps("ANT", Vector(10.0, 20.0, 30.0))

    val (avg, min) = dl.avgAndMin()

    assertEquals(avg, Some(20.0))
    assertEquals(min, Some(10.0))
  }

  test("avgAndMin: excludes laps by 1-based lapId") {
    // laps: lap1=10, lap2=20, lap3=30, lap4=40
    val dl = DriverLaps("ANT", Vector(10.0, 20.0, 30.0, 40.0))

    val exclude = mutable.BitSet(2, 4) // exclude lap2 and lap4 (1-based)
    val (avg, min) = dl.avgAndMin(exclude)

    // remaining: 10, 30 => avg=20, min=10
    assertEquals(avg, Some(20.0))
    assertEquals(min, Some(10.0))
  }

  test("avgAndMin: returns (None, None) when all laps are excluded") {
    val dl = DriverLaps("ANT", Vector(10.0, 20.0, 30.0))

    val excludeAll = mutable.BitSet(1, 2, 3)
    val (avg, min) = dl.avgAndMin(excludeAll)

    assertEquals(avg, None)
    assertEquals(min, None)
  }

  test("avgAndMin: returns (None, None) when laps vector is empty") {
    val dl = DriverLaps("ANT", Vector.empty)

    val (avg, min) = dl.avgAndMin()

    assertEquals(avg, None)
    assertEquals(min, None)
  }

  test("avgAndMin: BigDecimal rounding doesn’t change exact results for simple decimals") {
    val dl = DriverLaps("ANT", Vector(0.1, 0.2, 0.3))

    val (avg, min) = dl.avgAndMin()

    // avg = 0.2, min = 0.1 exactly representable as BigDecimal->Double here
    assertEquals(avg, Some(0.2))
    assertEquals(min, Some(0.1))
  }
}