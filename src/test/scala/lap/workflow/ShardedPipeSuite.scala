package lap.workflow

import cats.effect._
import cats.syntax.all._
import fs2._
import lap.domain.{DriverId, DriverLaps}
import lap.metrics.DriverMetrics
import lap.workflow.metrics.{DriverMessage, LapsMsg}
import munit.CatsEffectSuite

import scala.concurrent.duration.DurationInt

final class ShardedPipeSuite extends CatsEffectSuite {

  private def mkMetrics(d: DriverId): DriverMetrics =
    DriverMetrics(
      driver = d,
      avgLapTime = 0.0.some,
      fastestLapTime = 0.0.some,
      avgPitstopTime = None,
      fastestPitstopTime = None,
      avgPitstopLoss = None,
      smallestPitstopLoss = None
    )

  /** Find 2 driver ids that map to different shards for n=2 (deterministic). */
  private def findDriversForDifferentShards(n: Int): (DriverId, DriverId) = {
    val candidates = Iterator.from(1).map(i => s"DRV$i").take(5000).toVector
    val grouped = candidates.groupBy(d => ShardedPipe.shardOf(d, n))
    val keys = grouped.keys.toVector.sorted
    require(keys.size >= 2, "Could not find at least 2 distinct shards in candidates")
    (grouped(keys(0)).head, grouped(keys(1)).head)
  }

  test("ShardedPipe: correctness - routes by driver and emits one metric per message") {
    val shards = 4
    val queueBound = 128

    val drivers = (1 to 20).map(i => s"DRV$i").toVector

    // workerPipe emits one metric per input message
    val workerPipe: Pipe[IO, DriverMessage, DriverMetrics] =
      _.map(msg => mkMetrics(msg.driver))

    val in: Stream[IO, DriverMessage] =
      Stream.emits(drivers).map(d => LapsMsg(DriverLaps(d, Vector.empty)))

    in.through(
        ShardedPipe.pipe[IO, DriverMessage, DriverMetrics](shards, queueBound, workerPipe, _.driver)
      )
      .compile
      .toList
      .map { out =>
        val outDrivers = out.map(_.driver).toSet
        assertEquals(out.size, drivers.size)
        assertEquals(outDrivers, drivers.toSet)
      }
  }

  test("ShardedPipe: parallelism - two shards process concurrently (barrier-based)") {
    val shards = 2
    val queueBound = 128

    val (d1, d2) = findDriversForDifferentShards(shards)
    assertNotEquals(ShardedPipe.shardOf(d1, shards), ShardedPipe.shardOf(d2, shards)) // sanity check

    for {
      started1 <- Deferred[IO, Unit]
      started2 <- Deferred[IO, Unit]
      gate     <- Deferred[IO, Unit]

      // Worker pipe: on each message, signal "started", then block on gate, then emit.
      // If shards are truly concurrent, BOTH started1 and started2 will complete
      // even though the gate is closed.
      workerPipe = (in: Stream[IO, DriverMessage]) =>
        in.evalMap { msg =>
          val started =
            if (msg.driver == d1) started1.complete(()).void
            else if (msg.driver == d2) started2.complete(()).void
            else IO.unit

          started >> gate.get >> IO.pure(mkMetrics(msg.driver))
        }

      in =
        Stream(
          LapsMsg(lap.domain.DriverLaps(d1, Vector.empty)),
          LapsMsg(lap.domain.DriverLaps(d2, Vector.empty))
        )

      fiber <-
        in.through(
            ShardedPipe.pipe[IO, DriverMessage, DriverMetrics](shards, queueBound, workerPipe, _.driver)
          )
        .compile
        .toList
        .start

      // Wait until both shards have started processing (should happen before releasing gate)
      _ <- started1.get.timeout(2.seconds)
      _ <- started2.get.timeout(2.seconds)

      // Release both workers
      _ <- gate.complete(()).void

      out <- fiber.joinWithNever
    } yield {
      assertEquals(out.map(_.driver).toSet, Set(d1, d2))
    }
  }

  test("ShardedPipe: invalid config - shards <= 0 should fail") {
    val workerPipe: Pipe[IO, DriverMessage, DriverMetrics] =
      _.map(msg => mkMetrics(msg.driver))

    val in: Stream[IO, DriverMessage] =
      Stream.emit(LapsMsg(DriverLaps("DRV1", Vector.empty)))

    in.through(
        ShardedPipe.pipe[IO, DriverMessage, DriverMetrics](shards = 0, queueBound = 128, workerPipe, _.driver)
      )
      .compile
      .toList
      .attempt
      .map {
        case Left(e: IllegalArgumentException) =>
          assert(e.getMessage.toLowerCase.contains("shards"))
        case Left(other) =>
          fail(s"Expected IllegalArgumentException, got: ${other.getClass.getName}: ${other.getMessage}")
        case Right(v) =>
          fail(s"Expected failure, got success: $v")
      }
  }

  test("ShardedPipe: invalid config - queueBound <= 0 should fail") {
    val workerPipe: Pipe[IO, DriverMessage, DriverMetrics] =
      _.map(msg => mkMetrics(msg.driver))

    val in: Stream[IO, DriverMessage] =
      Stream.emit(LapsMsg(DriverLaps("DRV1", Vector.empty)))

    in.through(
        ShardedPipe.pipe[IO, DriverMessage, DriverMetrics](shards = 2, queueBound = 0, workerPipe, _.driver)
      )
      .compile
      .toList
      .attempt
      .map {
        case Left(e: IllegalArgumentException) =>
          assert(e.getMessage.toLowerCase.contains("queue"))
        case Left(other) =>
          fail(s"Expected IllegalArgumentException, got: ${other.getClass.getName}: ${other.getMessage}")
        case Right(v) =>
          fail(s"Expected failure, got success: $v")
      }
  }
}
