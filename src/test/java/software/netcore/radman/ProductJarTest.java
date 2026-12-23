package software.netcore.radman;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathFactory;
import java.io.File;

import static org.assertj.core.api.Assertions.assertThat;

class ProductJarTest {

    /**
     * Spring LDAP uses this package directly, and Java 17 and later refuse that unless the manifest of the started jar
     * exports it. RadMan then does not start, not even with LDAP switched off. Java 8, which runs the build, ignores the
     * entry, so no other test would notice that it is missing.
     */
    @Test
    void manifestExportsTheLdapPackageThatSpringNeedsOnNewerJava() throws Exception {
        Document pom = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new File("pom.xml"));

        String exports = XPathFactory.newInstance().newXPath().evaluate("/project/build/plugins"
                + "/plugin[artifactId='maven-jar-plugin']/configuration/archive/manifestEntries/Add-Exports", pom);

        assertThat(exports.trim().split("\\s+")).contains("java.naming/com.sun.jndi.ldap");
    }

}
