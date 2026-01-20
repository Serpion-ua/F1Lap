package lap.workflow.output

import cats.effect.IO
import fs2.io.file.{Files, Path}
import fs2.text
import lap.domain.{MetricType, RankedDriver, TopNResults}
import munit.CatsEffectSuite

import java.util.UUID

final class TopNCsvWriterSuite extends CatsEffectSuite {

  private def readUtf8(path: Path): IO[String] =
    Files[IO]
      .readAll(path)
      .through(text.utf8.decode)
      .compile
      .string

  private def mkTempDir(prefix: String): IO[Path] = {
    val base = Path(sys.props.getOrElse("java.io.tmpdir", "."))
    val dir  = base / s"$prefix-${UUID.randomUUID().toString}"
    Files[IO].createDirectories(dir).as(dir)
  }

  test("TopNCsvWriter writes header and rows in metric order with ranking and formatting") {
    mkTempDir("f1lap-topn").flatMap { tmpDir =>
      val outPath = tmpDir / "out" / "top_n.csv"

      val results = TopNResults(
        top = Map(
          MetricType.FastestLap -> Vector(
            RankedDriver("VER", 90.047),
            RankedDriver("NOR", 90.120)
          ),
          MetricType.AvgLap -> Vector(
            RankedDriver("ALB", 90.452)
          )
        ),
        n = 3
      )

      for {
        _ <- TopNCsvWriter.write[IO](outPath, results)
        content <- readUtf8(outPath)
      } yield {
        val lines = content.split(nl).toVector.filter(_.nonEmpty)

        assertEquals(lines.head, "metric,rank,driver,value_sec")

        val expected = Vector(
          "metric,rank,driver,value_sec",
          "Average lap time,1,ALB,90.452",
          "Fastest lap time,1,VER,90.047",
          "Fastest lap time,2,NOR,90.120"
        )

        assertEquals(lines, expected)
      }
    }
  }

  test("TopNCsvWriter escapes CSV fields (comma, quotes, newline)") {
    mkTempDir("f1lap-topn-esc").flatMap { tmpDir =>
      val outPath = tmpDir / "top_n.csv"

      val weirdDriver = "DR, \"X\"\nY"

      val results = TopNResults(
        top = Map(
          MetricType.AvgLap -> Vector(RankedDriver(weirdDriver, 1.2))
        ),
        n = 3
      )

      for {
        _ <- TopNCsvWriter.write[IO](outPath, results)
        content <- readUtf8(outPath)
      } yield {
        val nl = System.lineSeparator()
        assert(content.startsWith("metric,rank,driver,value_sec" + nl))

        // Because the driver contains a newline, the row spans multiple physical lines. .
        assert(content.contains("Average lap time,1,"))
        assert(content.contains("\"DR, \"\"X\"\"\nY\""))
        assert(content.contains(",1.200" + nl) || content.contains(",1.200\r\n"))
      }
    }
  }

  test("TopNCsvWriter writes only header when results.top is empty") {
    mkTempDir("f1lap-topn-empty").flatMap { tmpDir =>
      val outPath = tmpDir / "top_n.csv"
      val results = TopNResults(top = Map.empty, n = 3)

      for {
        _ <- TopNCsvWriter.write[IO](outPath, results)
        content <- readUtf8(outPath)
      } yield {
        val expected = "metric,rank,driver,value_sec" + System.lineSeparator()
        assertEquals(content, expected)
      }
    }
  }
}