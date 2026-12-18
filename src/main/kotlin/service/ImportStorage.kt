package service

import io.minio.GetObjectArgs
import io.minio.MinioClient
import io.minio.PutObjectArgs
import io.minio.RemoveObjectArgs
import org.springframework.core.env.Environment
import org.springframework.stereotype.Component

@Component
class ImportStorage(env: Environment) {
  private val bucket = env.getProperty("S3_BUCKET", "route-imports")
  private val client = MinioClient.builder()
    .endpoint(env.getRequiredProperty("S3_ENDPOINT"))
    .credentials(env.getRequiredProperty("AWS_ACCESS_KEY_ID"), env.getRequiredProperty("AWS_SECRET_ACCESS_KEY"))
    .build()

  fun put(key: String, csv: ByteArray) {
    client.putObject(
      PutObjectArgs.builder().bucket(bucket).`object`(key)
        .stream(csv.inputStream(), csv.size.toLong(), -1).contentType("text/csv").build()
    )
  }

  fun read(key: String): ByteArray = client.getObject(
    GetObjectArgs.builder().bucket(bucket).`object`(key).build()
  ).use { it.readBytes() }

  fun remove(key: String) {
    client.removeObject(RemoveObjectArgs.builder().bucket(bucket).`object`(key).build())
  }
}
