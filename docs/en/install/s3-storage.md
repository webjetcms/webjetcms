# S3 storage

WebJET CMS can store files and images in S3-based storage. Editors use the existing explorer, upload, and gallery. The application accesses files via `IwcmFile`, `IwcmInputStream`, and `IwcmOutputStream` ; the file URLs remain the same.

S3 is intended for new projects that use it from the start. Existing projects keep their local or database storage; the default value of `s3Enabled=false` is unchanged.

## Local server

[SeaweedFS](https://github.com/seaweedfs/seaweedfs) is available for development under the Apache-2.0 license. The Docker configuration uses version `4.55`. The variable `S3_BUCKET` specifies the name of the bucket that SeaweedFS creates on startup. The default name `webjet-autotest` is also used by the **Debug Docker S3** profile.

```sh
docker compose -f .devcontainer/s3/docker-compose-s3.yml up -d --wait
```

The API is available at `http://localhost:9000`, the access key is `webjet-local` and the secret key is `webjet-local-secret`. You can view the uploaded files in a browser via the [Filer UI for the default bucket](http://127.0.0.1:8888/buckets/webjet-autotest/). Both ports are only available on the local interface. The data remains in the named Docker volume even after the container is stopped.

The integration layer uses the [MinIO Java SDK](https://github.com/minio/minio-java) licensed under Apache-2.0. The client does not require a MinIO server. The MinIO server has a separate licensing and distribution mode; its current state is listed in the [MinIO repository](https://github.com/minio/minio).

## WebJET configuration

Create the bucket before enabling the integration. We recommend supplying the credentials via [external configuration](external-configuration.md). Example values ​​for local Docker:

```java
Constants.setString("s3Url", "http://localhost:9000");
Constants.setString("s3AccessKey", "webjet-local");
Constants.setString("s3SecretKey", "webjet-local-secret");
Constants.setString("s3BucketName", "webjet-autotest");
Constants.setString("s3UseForDirs", "/files,/images,/shared,/WEB-INF/imgcache/,/WEB-INF/formfiles/");
Constants.setBoolean("s3Enabled", true);
```

| Variable | Default value | Meaning |
| --- | --- | --- |
| `s3Enabled` | `false` | Turns on storage for selected folders. |
| `s3UseForDirs` | `/files,/images,/shared,/WEB-INF/imgcache/,/WEB-INF/formfiles/` | A comma-separated list of virtual folders. Applies to the folder and its children, not to similar prefixes, e.g. `/files-old`. |
| `s3Url` | empty | S3 API URL including protocol and port, if applicable. |
| `s3AccessKey` | empty | Access key for static login. |
| `s3SecretKey` | empty | Secret key for static login. |
| `s3BucketName` | empty | Existing bucket. |
| `s3AwsEnable` | `false` | It will use the AWS IAM credentials provider from the SDK instead of static keys. |
| `s3AwsRegion` | `eu-central-1` | S3 API region. |
| `s3MetaCacheTtlSec` | `5` | Folder metadata validity in seconds. Zero disables caching. |
| `s3MetaCacheMaxDirs` | `500` | Maximum number of folders in the cache. Zero disables the cache. |

Restart WebJET after changing the connection, login details or cache parameters. Temporary uploads in `/WEB-INF/tmp`, administration and executable JSP/class files remain local. Do not save the entire website by specifying the root `/`.

S3 also works with an empty value `cloudStaticFilesDir`. The `enableStaticFilesExternalDir` setting affects not only files but also the division of database data for the gallery and other applications by domain.

### Domains and object keys

At `enableStaticFilesExternalDir=false`, all domains use the prefix `defaulthost/`. If two websites point to the same virtual path `/files/manual.pdf`, they read and modify the same object `defaulthost/files/manual.pdf`. The prefix `defaulthost/` is used even when `multiDomainEnabled` is disabled.

If both `multiDomainEnabled` and `enableStaticFilesExternalDir` are enabled, each website has its own prefix. For example, on `www.example.org` the file is saved as `example.org/files/manual.pdf`. WebJET converts the domain name to lowercase and removes the leading `www.`. The cloud installation also adds subfolders based on the first three letters. The `/shared` folder and its previews are common to all domains. When working with domain files outside of HTTP requests, set the domain in `RequestBean` before opening the file or stream.

When [deleting files with a page](../redactor/webpages/README.md#deleting-page-files), WebJET checks whether the original page domain uses the same S3 prefix as the active domain. If the prefixes differ or the original prefix is unknown, WebJET keeps the files in S3.

Changing the mode will change the keys under which WebJET searches for files. If the bucket already contains files under the original prefixes, they must be moved before switching. When merging domains into `defaulthost/`, first check whether files with the same path also have the same content.

### Empty bucket

When S3 is enabled, WebJET will create the missing folders from `s3BucketName` in the bucket `s3UseForDirs` at startup. With the default settings, you will immediately see `/files`, `/images` and `/shared` in Explorer. WebJET will also recognize folders in which objects are already stored. For domain prefixes, it will prepare folders for each configured domain and create the common folder `/shared` once.

For nested S3 paths, WebJET will also prepare missing local parent folders. For example, for `s3UseForDirs=/files/customer/assets`, it will create `/files/customer` on disk and `assets` in S3. Local files are not copied to S3 during initialization.

### Operation

The account needs at least permissions to list objects in the bucket and to read, write, and delete objects used by WebJET. A move in S3 copies objects to new keys and only then deletes the source. A move of an entire folder is not a transaction: partial target copies may remain in the event of an outage, and the error is reported to the caller.

When there is a name conflict in the explorer, the **Backup** option copies the original object to the first free numbered name in the same storage. The original file remains available until it is replaced by new content. If the backup fails or the user does not have permission, the upload will stop before the original file is overwritten.

**Update file** option will replace the contents of the selected S3 file and preserve its name even when uploading in parts. When `iwfs_useVersioning` is enabled, after a successful write, the file history is also saved over the existing configuration `fileHistoryPath`. An interrupted or unsuccessful S3 write will not create a new version of the history.

[Planned Publishing](../redactor/webpages/planned-publishing.md) supports S3 and copying between S3 and local storage. It keeps backups of the original files and leaves working documents for republishing in case of an error.

The write is first stored in a unique JVM temporary file and published on success `close()`. The local temporary disk must have capacity for concurrent uploads. RAM is not used for the entire file. Code that catches an input error during copying must call `IwcmOutputStream.abort()` to avoid publishing incomplete content; `FileTools.copyFile` handles this automatically.

Changes made by this node invalidate the cached metadata. Another node or external S3 client may not see the change until `s3MetaCacheTtlSec` has elapsed. A connection or permission error must not be interpreted as an empty folder or missing file. WebJET does not look for an old local copy in the configured S3 branch. HTTP downloads support `HEAD`, `ETag`, conditional requests, and byte ranges.

Custom extensions that directly use `java.io.File`, `FileInputStream` or `FileOutputStream` must be modified to use the WebJET API. External tools need a temporary local copy. The kernel creates one for image operations, including JPEG/PNG watermarking, as well as for video conversion and preview creation. It saves the finished results back to S3 and deletes the temporary files. ImageMagick and ffmpeg must be available and configured on the server. If the conversion fails, the source video is preserved.

## Testing

```sh
./gradlew test --tests 'sk.iway.iwcm.io.s3.*'
./gradlew s3IntegrationTest
```

The `s3IntegrationTest` task requires a running S3 server; the regular `test` does not. The default connection corresponds to the specified Docker. You specify a different test repository with the variables `S3_ENDPOINT`, `S3_ACCESS_KEY`, `S3_SECRET_KEY`, `S3_BUCKET`. Use a dedicated test bucket. The tests create and delete unique folders `autotest-s3-*`.

Tests check for real objects in the bucket, diacritics, null files, multipart notation, more than 1,000 objects, implicit and empty folders, moves, domains, read and access errors, HTTP ranges, chunk upload, image editing, and previews. Validation against SeaweedFS is not a substitute for acceptance testing of a specific production S3 provider or AWS IAM deployment.

The browser scripts are in the `src/test/webapp/tests/s3` folder. When running the tests, the current value of `s3Enabled` from the WebJET configuration is verified before the first S3 script. If it is `false`, the tests from this folder are skipped. With a value of `true`, they use the configured S3 connection and bucket, create isolated test folders, and restore the original `s3UseForDirs` after verification. Run them on a local test WebJET, the entire file including the cleanup scripts, without concurrent server compilation:

```sh
cd src/test/webapp
CODECEPT_URL='http://iwcm.interway.sk:8080' CODECEPT_SHOW=false npx codeceptjs run tests/s3/s3-storage.js
```

The login uses the default variable `CODECEPT_DEFAULT_PASSWORD`. Restart WebJET after testing to restore the configuration from the database. The DB ↔ S3 move test uses temporary tables `file_fat` and `file_data` in a single local MariaDB test session; it does not change the installation schema. The IAM provider is validated against a local IMDSv2 simulation.
