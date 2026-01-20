package lap.workflow

import cats.effect.Async
import cats.effect.std.Queue
import cats.syntax.all._
import fs2._
import lap.ShardingConfig

object ShardedPipe {

  def pipe[F[_]: Async, T, R](
      shards: Int,
      queueBound: Int,
      workerPipe: Pipe[F, T, R],
      keyExtractor: T => Any
  ): Pipe[F, T, R] = { in =>
    val shardQueuesF: F[Vector[Queue[F, Option[T]]]] = Vector.fill(shards)(Queue.bounded[F, Option[T]](queueBound)).sequence

    validate(shards, queueBound) >>
    Stream.eval(shardQueuesF).flatMap { queues =>
      val workers: Stream[F, R] =
        Stream
          .emits(queues)
          .map(q => Stream.fromQueueNoneTerminated(q).through(workerPipe))
          .parJoin(shards)

      val messagesStream: Stream[F, Unit] =
        in.evalMap { msg =>
          val shardIndex = shardOf(keyExtractor(msg), shards)
          queues(shardIndex).offer(Some(msg))
        }

      val router: Stream[F, Nothing] =
        messagesStream
          .onFinalize(queues.traverse_(_.offer(None)))
          .drain

      workers.concurrently(router)
    }
  }

  def shardOf(key: Any, n: Int): Int =
    (key.hashCode & 0x7fffffff) % n //& 0x7fffffff: keep all bits except the sign bit

  private def validate[F[_]: Async](shards: Int, queueBound: Int): Stream[F, Unit] =
    if (shards <= 0)
      Stream.raiseError(new IllegalArgumentException(s"shards must be > 0, got $shards"))
    else if (queueBound <= 0)
      Stream.raiseError(new IllegalArgumentException(s"queueBound must be > 0, got $queueBound"))
    else
      Stream.unit

  implicit class SharedPipeOps[F[_]: Async, T, R](workerPipe: Pipe[F, T, R]) {
    def sharded(keyExtractor: T => Any, shardingConfig: ShardingConfig): Pipe[F, T, R] =
      ShardedPipe.pipe(shardingConfig.shardCount, shardingConfig.queueBound, workerPipe, keyExtractor)
  }
}
