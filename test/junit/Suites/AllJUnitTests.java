package Suites;

import org.junit.platform.suite.api.SelectPackages;
import org.junit.platform.suite.api.Suite;
import org.junit.platform.suite.api.SuiteDisplayName;

/**
 * Every JUnit test of the game, Model, Controller and View, as one suite. test.bat and test.sh find the same tests by
 * scanning the class path, and leave the suites out of that scan so no test runs twice.
 */
@Suite
@SuiteDisplayName("All JUnit tests")
@SelectPackages({"Model", "Controller", "View"})
public class AllJUnitTests {
    // empty: the annotations say what the suite holds
}
