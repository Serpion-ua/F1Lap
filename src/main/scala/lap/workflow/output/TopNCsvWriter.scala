package lap.workflow.output

import cats.effect.Sync
import cats.syntax.all._
import fs2.io.file.{Files, Path}
import fs2.{Pure, Stream, text}
import lap.domain.{MetricType, TopNResults}

object TopNCsvWriter {
  def write[F[_]: Sync: Files](outPath: Path, results: TopNResults): F[Unit] =
    outPath.parent.fold(Sync[F].unit)(Files[F].createDirectories) >>
      render(results)
        .through(text.utf8.encode)
        .through(Files[F].writeAll(outPath))
        .compile
        .drain

  private def render[F[_]](results: TopNResults): Stream[F, String] = {

    val header = Stream.emit[F, String](s"metric,rank,driver,value_sec$nl")

    val body = Stream
      .emits[F, MetricType](MetricType.values.toVector)
      .flatMap { mt => renderMetricType(results, mt) }

    header ++ body
  }

  private def renderMetricType(results: TopNResults, mt: MetricType): Stream[Pure, String] = {
    results.top.get(mt) match {
      case None => Stream.empty
      case Some(entries) =>
        Stream.emits(entries.zipWithIndex).map { case (rd, idx) =>
          val metric = csvEscape(mt.label)
          val rank = (idx + 1).toString
          val driver = csvEscape(rd.driver)
          val value = formatDouble(rd.value)

          s"$metric,$rank,$driver,$value$nl"
        }
    }
  }
}
