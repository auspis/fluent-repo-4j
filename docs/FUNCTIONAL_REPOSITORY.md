# Functional Repositories

Functional repositories return the outcome of an operation instead of throwing it. The return type says whether the
value can be missing:

|        Type         |             States             |                                   Returned by                                   |
|---------------------|--------------------------------|---------------------------------------------------------------------------------|
| `Result<T>`         | `Success`, `Failure`           | saves, deletes, `count`, `existsById`, lists and pages (empty ones are success) |
| `OptionalResult<T>` | `Found`, `NotFound`, `Failure` | `findById` and the derived queries for a single value                           |

## Interfaces

```java
public interface UserRepository
        extends FunctionalCrudRepository<User, Long>,
                FunctionalPagingAndSortingRepository<User, Long> {

    OptionalResult<User> findByEmail(String email);
    Result<List<User>> findByName(String name);
    Result<Long> countByActive(Boolean active);
    Result<Boolean> existsByEmail(String email);
    Result<Long> deleteByEmail(String email);
}
```

- `FunctionalCrudRepository<T, ID>` for CRUD.
- `FunctionalPagingAndSortingRepository<T, ID>`, added to it, for paging and sorting.
- `FunctionalReadRepository<T, ID>` or `FunctionalWriteRepository<T, ID>` alone, for a repository that only reads or
  only writes.
- `Repository<T, ID>` with only the methods you need, as usual in Spring Data: declare all of them with `Result` or
  `OptionalResult`.

## Using a result

Find a user by email, rename it if it exists, insert it otherwise:

```java
Result<User> saved = functionalUserRepository
        .findByEmail("ann@example.com")
        .map(found -> {
            found.setName("Ann");
            return found;
        })
        .orIfNotFound(() -> new User("Ann", "ann@example.com"))
        .flatMap(functionalUserRepository::save);
```

`fold` takes a function for each state:

```java
String answer = functionalUserRepository
        .findByEmail("ann@example.com")
        .fold(
                found -> found.getName(),
                () -> "unknown user",
                failure -> "try again later");
```

|                          Method                           |                               Use                               |
|-----------------------------------------------------------|-----------------------------------------------------------------|
| `map`                                                     | changes the value; a null one in `OptionalResult` is `NotFound` |
| `flatMap`                                                 | continues with an operation that returns a `Result`             |
| `flatMapOptional`                                         | continues with an operation that returns an `OptionalResult`    |
| `orIfNotFound`                                            | supplies the missing value; a failure stays a failure           |
| `fold`                                                    | turns each state into a value                                   |
| `orElseThrow`                                             | returns the value, or throws the exception of the failure       |
| `peek`, `isSuccess`, `isFound`, `isNotFound`, `isFailure` | observe the result                                              |
| `rollbackOnFailure`                                       | see [Transactions](#transactions)                               |

## Failures

A method that returns a `Result` or an `OptionalResult` does not throw `DataAccessException`: it returns a `Failure`
whose `cause()` is that exception.

```java
String answer = functionalUserRepository
        .save(user)
        .fold(
                saved -> "saved",
                failure -> failure.cause() instanceof DuplicateKeyException
                        ? "email already used"
                        : "try again later");
```

Programming errors, such as a field of a type that the library does not support, are still thrown.

## Transactions

A `Failure` marks the current transaction to be rolled back, so that nothing is committed by halves. In a
`@Transactional` method that returns the failure, call `rollbackOnFailure()`:

```java
@Transactional
public Result<User> register(User user) {
    return functionalUserRepository.save(user).rollbackOnFailure();
}
```

- Without `rollbackOnFailure()` the caller of that method gets `UnexpectedRollbackException` instead of the result.
- With `TransactionTemplate`, `rollbackOnFailure()` has no effect: call `status.setRollbackOnly()` in the callback.
- `rollbackOnFailure()` acts on the innermost `@Transactional` method. In a `TransactionTemplate` nested in such a
  method it would mark the transaction of the method, not of the template.
- `JpaTransactionManager` and `JtaTransactionManager` behave in the same way: the commit of a transaction with a
  `Failure` fails with `UnexpectedRollbackException`.
- To try an operation that may fail without losing the rest, run it with the propagation `REQUIRES_NEW` or `NESTED`.

## Derived query return types

|       Query       |                                  Return type                                  |
|-------------------|-------------------------------------------------------------------------------|
| `findBy...`, one  | `OptionalResult<T>`                                                           |
| `findBy...`, many | `Result<List<T>>`, `Result<Stream<T>>`, `Result<Page<T>>`, `Result<Slice<T>>` |
| `countBy...`      | `Result<Long>`                                                                |
| `existsBy...`     | `Result<Boolean>`                                                             |
| `deleteBy...`     | `Result<Long>`, `Result<Integer>`, `Result<Boolean>`                          |

Any other combination is rejected when the application starts. A page or a slice needs a `Pageable` parameter, and a
method with a `Pageable` cannot have a `Sort` or a `Limit`, as in Spring Data.
