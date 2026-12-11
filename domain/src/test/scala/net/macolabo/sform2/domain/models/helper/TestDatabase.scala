package net.macolabo.sform2.domain.models.helper

import com.typesafe.config.Config
import play.api.{Environment, Mode}
import play.api.db.Databases
import play.api.db.evolutions.{EnvironmentEvolutionsReader, Evolutions}

import java.io.File

/**
 * テスト用 DB（sform_test）のスキーマを adminApi の evolutions（adminApi/conf/evolutions/default）で最新にする。
 * スキーマの正は adminApi の evolutions なので、テスト用に DDL を別途書かないこと。
 * JVM 内で1回だけ実行する（sbt はリポジトリルートをカレントディレクトリとしてテストを実行する）。
 */
object TestDatabase {
  @volatile private var migrated = false

  def migrate(config: Config): Unit = synchronized {
    if (!migrated) {
      // 見つからないと evolutions を1つも適用せずに進み、後続のテストが分かりにくい理由で失敗するので、ここで止める
      val evolutionsDir = new File("adminApi/conf/evolutions/default")
      require(evolutionsDir.isDirectory, s"evolutions が見つかりません: ${evolutionsDir.getAbsolutePath}（sbt はリポジトリルートで実行すること）")
      val db = Databases(
        driver = config.getString("db.test.driver"),
        url = config.getString("db.test.url"),
        name = "default",
        config = Map(
          "username" -> config.getString("db.test.username"),
          "password" -> config.getString("db.test.password")
        )
      )
      try {
        val env = Environment(new File("adminApi"), getClass.getClassLoader, Mode.Test)
        Evolutions.applyEvolutions(db, new EnvironmentEvolutionsReader(env))
      } finally db.shutdown()
      migrated = true
    }
  }
}
