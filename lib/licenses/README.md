# Third-party licenses for bundled dependencies

IDENTIX redistributes the JAR files listed below inside `lib/`, and embeds the
DejaVu font files inside the application. Every license and NOTICE text here
was extracted **byte-for-byte** from the corresponding artifact (or copied from
the font license file already in this repository) so that the exact terms travel
with the redistribution.

Do not edit these text files. If a dependency is upgraded, re-extract its
licenses from the new artifact.

## Bundled artifacts

| Artifact in `lib/` | Version | License | Files in this folder | Upstream |
|---|---|---|---|---|
| `mysql-connector-j-9.3.0.jar` | 9.3.0 | GPLv2 with the Universal FOSS Exception 1.0 (the file also reproduces the third-party license terms shipped with the driver) | `LICENSE-mysql-connector-j.txt` | https://dev.mysql.com/downloads/connector/j/ |
| `javax.mail-1.6.2.jar` | 1.6.2 | Common Development and Distribution License (CDDL) 1.1 | `CDDL-1.1.txt` | https://javaee.github.io/javamail/ |
| `javax.activation-1.2.0.jar` | 1.2.0 | Common Development and Distribution License (CDDL) 1.1 | `CDDL-1.1.txt` (same text as JavaMail's) | https://javaee.github.io/javamail/ |
| `pdfbox-3.0.8.jar` | 3.0.8 | Apache License 2.0 (includes third-party components listed in its own LICENSE and NOTICE) | `LICENSE-pdfbox.txt`, `NOTICE-pdfbox.txt`, `Apache-2.0.txt` | https://pdfbox.apache.org/ |
| `pdfbox-io-3.0.8.jar` | 3.0.8 | Apache License 2.0 | `LICENSE-pdfbox-io.txt`, `NOTICE-pdfbox-io.txt`, `Apache-2.0.txt` | https://pdfbox.apache.org/ |
| `fontbox-3.0.8.jar` | 3.0.8 | Apache License 2.0, plus contributions and the Lohit fonts under the SIL Open Font License 1.1 | `LICENSE-fontbox.txt`, `NOTICE-fontbox.txt`, `Apache-2.0.txt` | https://pdfbox.apache.org/ |
| `commons-logging-1.4.0.jar` | 1.4.0 | Apache License 2.0 | `LICENSE-commons-logging.txt`, `NOTICE-commons-logging.txt`, `Apache-2.0.txt` | https://commons.apache.org/proper/commons-logging/ |

## Embedded font resources

| Resource | Location in the project | License | Files in this folder |
|---|---|---|---|
| DejaVu Sans, DejaVu Sans Bold | `src/citizen/resources/fonts/DejaVuSans.ttf`, `DejaVuSans-Bold.ttf` | Bitstream Vera Fonts license, plus the Arev Fonts license; DejaVu changes are public domain | `DejaVu-Bitstream-Vera.txt` (copy of `src/citizen/resources/fonts/DejaVu-LICENSE.txt`) |
| Lohit (inside FontBox) | inside `fontbox-3.0.8.jar` | SIL Open Font License 1.1 | included verbatim in `LICENSE-fontbox.txt` |

## Using `Apache-2.0.txt`

`Apache-2.0.txt` is the canonical Apache License 2.0 text, extracted from
`commons-logging-1.4.0.jar` (`META-INF/LICENSE.txt`). The PDFBox, PDFBox IO and
FontBox JARs each ship their own `LICENSE` file that repeats the Apache 2.0 text
and adds third-party component terms; those per-JAR files are preserved above
rather than replaced by the canonical text. The Apache 2.0 NOTICE files are
required to accompany the redistribution.

## MySQL Connector/J

`mysql-connector-j-9.3.0.jar` is the JDBC driver the application needs, and the
project references it at `lib/mysql-connector-j-9.3.0.jar`.

Connector/J 9.3.0 Community is distributed under version 2 of the GNU General
Public License (GPLv2) with the Universal FOSS Exception, version 1.0.
`LICENSE-mysql-connector-j.txt` is a byte-for-byte copy of the `LICENSE` file
from the MySQL Connector/J 9.3.0 distribution. It contains the GPLv2 text, the
Universal FOSS Exception 1.0 and the third-party license terms that ship with
the driver. Do not retype it.
