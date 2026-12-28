# spring-internals-lab

Small, runnable experiments that show how Spring works inside: the container, proxies, AOP and transactions.

Each lesson is one Java file with a `main` method. It breaks something first, prints what happened, then fixes it. JUnit 5 tests check every result, so the claims here are tested, not copied.

**Stack:** Java 17, Spring Boot 3.5, JUnit 5, Mockito, Resilience4j, Spring Retry, Caffeine, H2 (in memory). No database to install and no API key.

## Start with these three

**1. Two customers, one phone.** `@Transactional` alone does not stop overselling. From [IsolationAndLockingDemo](spring_transactions/1/src/main/java/com/interview/springtx/lesson03/IsolationAndLockingDemo.java):

```
C naive:       [SOLD, SOLD], sales=2
D atomic:      [OUT OF STOCK, SOLD], sales=1
E1 optimistic: [OptimisticLockingFailureException, SOLD], sales=1
E2 optimistic + retry: [OUT OF STOCK, SOLD], sales=1
F pessimistic: [OUT OF STOCK, SOLD], sales=1
```

**2. A slow payment call inside a transaction.** It holds a database connection the whole time. With a slow bank and enough customers, the pool runs empty. [OrderPaymentDemo](spring_transactions/1/src/main/java/com/interview/springtx/lesson04/OrderPaymentDemo.java) splits the work into two short transactions with the payment between them, and also covers double clicks, payment timeouts and the outbox pattern.

The good flow prints:

```
payment call 100, DB connections held meanwhile: 0
```

The big transaction prints:

```
payment call 100, DB connections held meanwhile: 1
```

**3. The annotation that silently does nothing.** Calling a method of the same class skips the proxy, so the advice never runs. The same trap breaks `@Transactional`, `@Async` and `@Cacheable`. [ProxyTrapsDemo](spring_aop/1/src/main/java/com/interview/springaop/lesson03/ProxyTrapsDemo.java) shows the trap and two fixes.

## What is inside

Four independent Maven projects. Read them in this order.

### 1. [spring_core](spring_core/1): the container (56 tests)

| Lesson | Shows |
|---|---|
| [IocDemo](spring_core/1/src/main/java/com/interview/springcore/lesson01/IocDemo.java) | Inversion of control with constructor injection |
| [StrategyToIocDemo](spring_core/1/src/main/java/com/interview/springcore/lesson02/StrategyToIocDemo.java), [InjectionDemo](spring_core/1/src/main/java/com/interview/springcore/lesson02/InjectionDemo.java) | From tight coupling to Spring in six steps; constructor vs setter injection |
| [CircularDependencyDemo](spring_core/1/src/main/java/com/interview/springcore/lesson03/CircularDependencyDemo.java) | Four circular dependency cases: which start and which fail |
| [BeanScopeDemo](spring_core/1/src/main/java/com/interview/springcore/lesson04/BeanScopeDemo.java) | Singleton vs prototype, and a prototype trapped inside a singleton |
| [LifecycleDemo](spring_core/1/src/main/java/com/interview/springcore/lesson05/LifecycleDemo.java) | Every lifecycle callback in order, from `BeanFactoryPostProcessor` to destroy |
| [EventsDemo](spring_core/1/src/main/java/com/interview/springcore/lesson06/EventsDemo.java) | Events and listeners |

The `before` packages in lessons 1 to 3 show the older XML style, to compare.

### 2. [spring_annotations](spring_annotations/1): annotations used in production (60 tests)

| Lesson | Shows |
|---|---|
| [AnnotationGapsDemo](spring_annotations/1/src/main/java/com/interview/springannotations/lesson01/AnnotationGapsDemo.java) | `@Configuration` vs `@Component`, `@Profile`, `@Resource` vs `@Autowired` |
| [ConfigPropertiesDemo](spring_annotations/1/src/main/java/com/interview/springannotations/lesson02/ConfigPropertiesDemo.java) | `@Value`, `@ConfigurationProperties`, `@Validated`, `@ConditionalOnProperty` |
| [AsyncScheduledDemo](spring_annotations/1/src/main/java/com/interview/springannotations/lesson03/AsyncScheduledDemo.java) | `@Async` errors and trace ids on another thread, `@Scheduled` pools, one job on two pods |
| [ProductionAnnotationsDemo](spring_annotations/1/src/main/java/com/interview/springannotations/lesson04/ProductionAnnotationsDemo.java) | `@Retryable`, `@CircuitBreaker`, `@Cacheable` with expiry |

### 3. [spring_aop](spring_aop/1): proxies (38 tests)

| Lesson | Shows |
|---|---|
| [AopBasicsDemo](spring_aop/1/src/main/java/com/interview/springaop/lesson01/AopBasicsDemo.java) | All advice types and the order they run in |
| [ProxyByHandDemo](spring_aop/1/src/main/java/com/interview/springaop/lesson02/ProxyByHandDemo.java) | The same proxies built by hand with `ProxyFactory`; JDK vs CGLIB; static vs dynamic pointcuts |
| [ProxyTrapsDemo](spring_aop/1/src/main/java/com/interview/springaop/lesson03/ProxyTrapsDemo.java) | Self-invocation, `final` methods, the order of two aspects |

### 4. [spring_transactions](spring_transactions/1): transactions (71 tests)

| Lesson | Shows |
|---|---|
| [TransactionBasicsDemo](spring_transactions/1/src/main/java/com/interview/springtx/lesson01/TransactionBasicsDemo.java) | Commit and rollback rules, checked exceptions, the swallowed exception |
| [PropagationDemo](spring_transactions/1/src/main/java/com/interview/springtx/lesson02/PropagationDemo.java) | `REQUIRED`, `REQUIRES_NEW`, `NESTED`, `MANDATORY` |
| [IsolationAndLockingDemo](spring_transactions/1/src/main/java/com/interview/springtx/lesson03/IsolationAndLockingDemo.java) | Dirty, non-repeatable and phantom reads; atomic update, optimistic and pessimistic locks |
| [OrderPaymentDemo](spring_transactions/1/src/main/java/com/interview/springtx/lesson04/OrderPaymentDemo.java) | A "Buy now" flow: short transactions, idempotency key, outbox |

These lessons use plain JDBC so that the SQL stays visible.

## Run it

You need Java 17 or newer and Maven.

```bash
git clone https://github.com/dpkb-dev/spring-internals-lab.git
cd spring-internals-lab/spring_transactions/1

# run one demo
mvn -q compile exec:java "-Dexec.mainClass=com.interview.springtx.lesson03.IsolationAndLockingDemo"

# run all tests of this project
mvn test
```

Some tests start a broken app on purpose, so a few `WARN` or `ERROR` lines in the log are expected. Look at the last lines: `Failures: 0, Errors: 0`.

Files named `*Practice.java` are unfinished exercises: the tests are left empty to be written again from memory. `mvn test` skips them.
