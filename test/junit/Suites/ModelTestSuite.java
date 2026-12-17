package Suites;

import org.junit.platform.suite.api.SelectPackages;
import org.junit.platform.suite.api.Suite;
import org.junit.platform.suite.api.SuiteDisplayName;

/**
 * The JUnit tests of the Model layer: the rules, the files and the online question bank. A suite, as in the TA's
 * JUnit slides (aggregating tests in suites), with JUnit 5's {@code @Suite} in place of JUnit 4's {@code
 * @RunWith(Suite.class)}. Run one layer with the command in README.md, with {@code --select-class
 * Suites.ModelTestSuite} after test.bat or test.sh has compiled the tests.
 */
@Suite
@SuiteDisplayName("Model tests")
@SelectPackages("Model")
public class ModelTestSuite {
    // empty: the annotations say what the suite holds
}
