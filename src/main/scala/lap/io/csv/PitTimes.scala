package lap.io.csv

import cats.effect.Sync
import cats.syntax.all._
import fs2.data.csv.Row
import fs2.io.file.{Files, Path}
import lap.domain.PitStop
import lap.io.csv.CsvHelper._
import org.typelevel.log4cats.Logger

class PitTimes[F[_]: Files: Sync: Logger](path: Option[Path], chunkSize: Int) extends CsvLineParser[F, PitStop](path, chunkSize) {
  override def parseLine(row: Row): F[Option[PitStop]] = {
    row.values.toList match {
      case List(a, b, c) =>
        (parseLapId(a), parseDriverId(b), parseTime(c)).mapN((lap, d, s) => PitStop(d, lap, s)).pure[F]
      case l =>
        Logger[F].warn(s"Line ${row.line.getOrElse(-1)}:\"$l\" doesn't have 3 columns. Skipped") >>
        Option.empty[PitStop].pure[F]
    }
  }
}
