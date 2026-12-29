# Contributing to the Warnings Next Generation Plugin

Thank you for your interest in the Jenkins Warnings Next Generation plugin!
This document describes how to contribute code to this plugin.

There is a lot more to the Jenkins project than just code.
For information on contributing to the Jenkins project overall, check out the [Jenkins contributing landing page](https://www.jenkins.io/participate/).

## Finding a Topic

Have a look at the [open issues](https://github.com/jenkinsci/warnings-ng-plugin/issues) if you do not have a specific topic in mind.
If you are planning a larger change or a new feature, then please open an issue first, so we can discuss the idea before you invest your time.

Please do not report security vulnerabilities in public issues or pull requests.
Follow the [process of the Jenkins project](https://www.jenkins.io/security/reporting/) instead.

## Parser Implementations

The parsers are not part of this plugin, they are developed in the [Static Analysis Model and Parsers](https://github.com/jenkinsci/analysis-model) library.
If you are planning to provide a new parser or to fix an existing one, then please create your pull request in that project.

## Getting Started

The build requires JDK 21 or newer. Maven is provided by the Maven wrapper:

1. Fork this repository and clone your fork.
2. Build the plugin without running the tests: `./mvnw -pl plugin -DskipTests -DskipITs verify`

If you want to see your changes in a running Jenkins instance, or if you want to work on several of the related plugins and libraries, then use the [development environment for the Warnings and Coverage plugins](https://github.com/uhafner/warnings-ng-plugin-devenv).
It contains a preconfigured Jenkins instance (using Docker) and a project for IntelliJ IDEA.

## Coding Guidelines

The most important conventions for code and tests, and the commands to build, test, and format the plugin are summarized in [AGENTS.md](AGENTS.md).
They apply to all contributions, whether you are using a coding agent or not.
A complete description of the coding style (currently only available in German) is part of a [separate repository](https://github.com/uhafner/codingstyle).

The following tools check your changes automatically during the Maven build:

- [Spotless](https://github.com/diffplug/spotless) (formatting)
- [Checkstyle](https://checkstyle.org/)
- [PMD](https://pmd.github.io/)
- [SpotBugs](https://spotbugs.github.io)
- [Error Prone](https://errorprone.info)

If you use the development environment mentioned above, then the matching formatter and inspection settings for IntelliJ IDEA are already configured.

## Using AI Tools

You can use AI tools to create your contribution.
However, you are responsible for the result: please review, understand, and test the changes before you submit them, and be prepared to answer questions about them.

## Proposing Changes

All changes are submitted and reviewed using [GitHub pull requests](https://docs.github.com/en/pull-requests):

1. Create a feature branch in your fork that is based on `main`.
2. Implement your change and add tests for it.
3. Format the sources, and run the static analysis and the affected tests, see [AGENTS.md](AGENTS.md).
4. Push the branch to your fork and create a pull request for the branch `main` of `jenkinsci/warnings-ng-plugin`.
5. Describe what you changed and why, and reference the related issue if there is one.
6. Wait for the results of the CI build and the review. Push additional commits to the same branch to address the feedback, the pull request will be updated automatically.

A maintainer assigns the required labels (so the label check fails until then) and merges the pull request once it is ready.
The new version of the plugin is then released automatically.

## Copyright

The Warnings Next Generation plugin is licensed under the [MIT license](./LICENSE).
We consider all contributions as MIT unless it is explicitly stated otherwise.
MIT-incompatible code contributions will be rejected.
Contributions under MIT-compatible licenses may also be rejected if they are not ultimately necessary.
