package lap.io.csv

import cats.effect.Sync
import fs2.data.csv._
import fs2.data.csv.lowlevel.rows
import fs2.io.file.{Files, Flags, Path}
import fs2.{Stream, text}

abstract class CsvLineParser[F[_]: Files: Sync, T](pathOpt: Option[Path], chunkSize: Int) {
  def readFileToStream(): Stream[F, T] = {
    pathOpt.fold(Stream.empty.covaryAll[F, T]) { path =>
      Files[F]
        .readAll(path, chunkSize, Flags.Read)
        .through(text.utf8.decode)
        .through(rows())
        .drop(1) //drop header
        .evalMap(parseLine)
        .unNone
    }
  }

  def parseLine(row: Row): F[Option[T]]
}
