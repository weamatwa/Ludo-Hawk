package Suites;

import org.junit.platform.suite.api.SelectPackages;
import org.junit.platform.suite.api.Suite;
import org.junit.platform.suite.api.SuiteDisplayName;

/**
 * The JUnit tests of the View layer: the Swing screens. A suite, as in the TA's JUnit slides (aggregating tests in
 * suites), with JUnit 5's {@code @Suite} in place of JUnit 4's {@code @RunWith(Suite.class)}. Run one layer with
 * the command in README.md, with {@code --select-class Suites.ViewTestSuite} after test.bat or test.sh has compiled
 * the tests.
 */
@Suite
@SuiteDisplayName("View tests")
@SelectPackages("View")
public class ViewTestSuite {
    // empty: the annotations say what the suite holds
}
