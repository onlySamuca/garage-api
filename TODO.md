# DaaS Garage

## Backlog

* Cleaner
* Separate entity from request/response objects
* Warn/Error messages when e-Broker is unreachable should have a delay between each logging
* The Scheduler's logging must be like the Publisher's, especially the handling of URLs
* Keep the Core return code along with the DaaS so it can help investigate issues
* Using the consensus API to coordinate the instances, who will be the leader and who will be the followers.
* Support for pre-auth (this is called void)

## Potential issues

* PCI and PII compliance when logging data
* The responses from the repositories are wrong when there are errors, because for the caller the return is always ok
* Currently, using the service and repository list methods only fetches the first page
* All http calls must be made by service classes. The problem is that the current service design is for database operations and does not adapt to http calls.
* We need to be very clear about the role that overdrafts play in accepting or rejecting garages. For example, some status currently have a higher priority than overdrafts and some garages have been rejected when the user expected they would be accepted.
  * An example of this inversion of priorities is when the Merchant is in a blocking state. In this case, even with overdraft turned on, the garage will be rejected.

## Technical debt

* Refactoring for parameter validation. It needs to be shared among all mutator methods.
* The list of tenants should come from the database, not from a static list in the code as it is today.

* Implement unit tests
* Implement regression tests
* Document application architecture
* Document complex code snippets

## Nice to have

* Multiple garage requests at once (batch).
* Try to execute synchronous if the user requests it and if it fails, it automatically turns into an asynchronous request.
* The time between calls can become quite long. We should be able to set a maximum delay.

## Brainstorm & Ideas

* Be able to configure per application the backoff multiplier used for retry delay.
* Once the transaction is found in Core, we need to check whether the garage is partial or full. This will allow us to track subsequent duplicate requests for the same transaction and mark them as duplicates.
* We could have a flag to control whether or not the garage request will be accepted, even when the merchant's status is invalid for a garage. This flag could be called 'disregard merchant status' or even 'override merchant status'. I think disregard expresses our intent better, as we are not changing the merchant's status, just ignoring it for the sake of this request.
  * Similar to overdraft, this flag requires that the requesting user be authenticated and that both the client application and the user have this permission in their claim set.

## Done (history)

* Backlog [x] Q3/2024 New field for order id
* Backlog [x] Q3/2024 New field to request a garage even if you have insufficient funds (authenticated user must have privileges to perform this action)
