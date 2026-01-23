package lap

import cats.effect.{ExitCode, IO}
import fs2.Stream
import fs2.io.file.{Files, Path}
import fs2.text
import munit.CatsEffectSuite
import lap.workflow.output.nl
import java.util.UUID

final class MainE2ESuite extends CatsEffectSuite {

  private def mkTempDir(prefix: String): IO[Path] = {
    val base = Path(sys.props.getOrElse("java.io.tmpdir", "."))
    val dir  = base / s"$prefix-${UUID.randomUUID().toString}"
    Files[IO].createDirectories(dir).as(dir)
  }

  private def writeUtf8(path: Path, content: String): IO[Unit] =
    Stream
      .emit(content)
      .through(text.utf8.encode)
      .through(Files[IO].writeAll(path))
      .compile
      .drain

  private def readUtf8(path: Path): IO[String] =
    Files[IO]
      .readAll(path)
      .through(text.utf8.decode)
      .compile
      .string

  private def withConfigFile[A](path: Path)(fa: IO[A]): IO[A] =
    IO.blocking(Option(System.getProperty("config.file"))).flatMap { old =>
      (IO.blocking(System.setProperty("config.file", path.toString)) *> fa)
        .guarantee(IO.blocking(old.fold(System.clearProperty("config.file"))(System.setProperty("config.file", _))))
    }

  test("Main E2E: runs with CLI args (top=5) and produces expected top_n.csv") {
    mkTempDir("f1lap-e2e").flatMap { dir =>
      val lapsPath     = dir / "lap_times.csv"
      val expectedPath = dir / "expected_top_n.csv"
      val outPath      = dir / "out" / "top_n.csv"
      val confPath     = dir / "application.conf"

      val lapsCsv =
        """driver,lap1,lap2,lap3
          |D1,10,10,10
          |D2,11,11,11
          |D3,9,9,9
          |D4,12,12,12
          |D5,8,8,8
          |""".stripMargin

      // Minimal HOCON config; paths are intentionally omitted so CLI overrides are used.
      val conf =
        s"""file-reader {
           |  chunk-size = 65536
           |}
           |
           |workflow {
           |  sharding {
           |    shard-count = 2
           |    queue-bound = 128
           |  }
           |}
           |
           |output {
           |  count = 3
           |  result-path = "ignored-by-cli.csv"
           |}
           |""".stripMargin

      // Expected CSV output from TopNCsvWriter for top=5.
      val expected =
        s"metric,rank,driver,value_sec$nl" +
          s"Average lap time,1,D5,8.000$nl" +
          s"Average lap time,2,D3,9.000$nl" +
          s"Average lap time,3,D1,10.000$nl" +
          s"Average lap time,4,D2,11.000$nl" +
          s"Average lap time,5,D4,12.000$nl" +
          s"Fastest lap time,1,D5,8.000$nl" +
          s"Fastest lap time,2,D3,9.000$nl" +
          s"Fastest lap time,3,D1,10.000$nl" +
          s"Fastest lap time,4,D2,11.000$nl" +
          s"Fastest lap time,5,D4,12.000$nl"

      val args = List(
        "--laps", lapsPath.toString,
        "--top", "5",
        "--out", outPath.toString
        // no --pits
      )

      for {
        _ <- writeUtf8(lapsPath, lapsCsv)
        _ <- writeUtf8(expectedPath, expected)
        _ <- writeUtf8(confPath, conf)

        _ <- withConfigFile(confPath) {
          // Run the app
          for {
            exit <- Main.run(args)
            _ = assertEquals(exit, ExitCode.Success)

            actual   <- readUtf8(outPath)
            expected <- readUtf8(expectedPath)

            _ = assertEquals(actual, expected)
          } yield ()
        }
      } yield ()
    }
  }

  test("Main E2E: runs with pits (top=5) and produces expected top_n.csv") {
    mkTempDir("f1lap-e2e-pits").flatMap { dir =>
      val lapsPath     = dir / "lap_times.csv"
      val pitsPath     = dir / "pit_times.csv"
      val expectedPath = dir / "expected_top_n.csv"
      val outPath      = dir / "out" / "top_n.csv"
      val confPath     = dir / "application.conf"

      // 3 drivers; A and B have pit stops; C has none.
      //
      // A: laps = [10,20,10,10], pit at lap2
      //   avgLap = 12.5, fastestLap = 10
      //   baselineNonPit (exclude lap2) = (10+10+10)/3 = 10
      //   pitLoss@2 = (20-10)+(10-10)=10
      //
      // B: laps = [9,9,30,9], pit at lap3
      //   avgLap = 14.25, fastestLap = 9
      //   baselineNonPit (exclude lap3) = (9+9+9)/3 = 9
      //   pitLoss@3 = (30-9)+(9-9)=21
      //
      // C: laps = [8,8,8,8], no pit data => excluded from pit metrics.
      // D: laps = None, pit at lap 4

      val lapsCsv =
        """driver,lap1,lap2,lap3,lap4
          |A,10,20,10,10
          |B,9,9,30,9
          |C,8,8,8,8
          |""".stripMargin

      val pitsCsv =
        """lap,driver,pit_seconds
          |2,A,2.5
          |3,B,2.0
          |5,D,1.9
          |""".stripMargin

      // Minimal HOCON config; CLI overrides the important fields.
      val conf =
        s"""file-reader {
           |  chunk-size = 65536
           |}
           |
           |workflow {
           |  sharding {
           |    shard-count = 2
           |    queue-bound = 128
           |  }
           |}
           |
           |output {
           |  count = 3
           |  result-path = "ignored-by-cli.csv"
           |}
           |""".stripMargin

      val expected =
        s"metric,rank,driver,value_sec$nl" +
          s"Average lap time,1,C,8.000$nl" +
          s"Average lap time,2,A,12.500$nl" +
          s"Average lap time,3,B,14.250$nl" +
          s"Fastest lap time,1,C,8.000$nl" +
          s"Fastest lap time,2,B,9.000$nl" +
          s"Fastest lap time,3,A,10.000$nl" +
          s"Average pit stop time,1,D,1.900$nl" +
          s"Average pit stop time,2,B,2.000$nl" +
          s"Average pit stop time,3,A,2.500$nl" +
          s"Fastest pit stop time,1,D,1.900$nl" +
          s"Fastest pit stop time,2,B,2.000$nl" +
          s"Fastest pit stop time,3,A,2.500$nl" +
          s"Average pit stop time loss,1,A,10.000$nl" +
          s"Average pit stop time loss,2,B,21.000$nl" +
          s"Smallest pit stop time loss,1,A,10.000$nl" +
          s"Smallest pit stop time loss,2,B,21.000$nl"

      val args = List(
        "--laps", lapsPath.toString,
        "--pits", pitsPath.toString,
        "--top", "5",
        "--out", outPath.toString
      )

      for {
        _ <- writeUtf8(lapsPath, lapsCsv)
        _ <- writeUtf8(pitsPath, pitsCsv)
        _ <- writeUtf8(expectedPath, expected)
        _ <- writeUtf8(confPath, conf)

        _ <- withConfigFile(confPath) {
          for {
            exit <- Main.run(args)
            _ = assertEquals(exit, ExitCode.Success)

            actual   <- readUtf8(outPath)
            expected <- readUtf8(expectedPath)
            _ = assertEquals(actual, expected)
          } yield ()
        }
      } yield ()
    }
  }
}
