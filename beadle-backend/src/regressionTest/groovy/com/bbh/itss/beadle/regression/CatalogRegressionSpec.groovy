package com.bbh.itss.beadle.regression

import static com.bbh.itss.beadle.support.ChangeFixtures.tasksJson
import static com.bbh.itss.beadle.support.ChangeFixtures.templateJson

class CatalogRegressionSpec extends ChangeRegressionSpecification {

    def "a product is created, renamed at its version and deleted while its changes keep its name"() {
        given:
        def name = "Ledger ${uniqueCode()}".toString()

        when:
        def created = api.post('/api/products', product(name: name, businessServiceId: 4), token)

        then:
        created.status == 201
        created.header('Location') == "$api.baseUrl/api/products/${created.json.id}"
        created.json == [id          : created.json.id, name: name, ownerTeam: 'Technology Architecture',
                         contactEmail: 'ta-team@bbh.com', businessServiceId: 4, businessServiceName: 'Custody', version: 0,
                         updatedAt   : created.json.updatedAt]
        api.get("/api/products?search=${enc(name.toUpperCase())}").json*.id == [created.json.id]
        api.post('/api/products', product(name: ' ', contactEmail: 'not an address'), token)
                .json.problems*.field.sort() == ['contactEmail', 'name']

        when:
        def renamed = api.put("/api/products/$created.json.id", product(code: 'OTHER', name: "Renamed $name",
                ownerTeam: ' ', businessServiceId: 3, version: 0), token)
        def stale = api.put("/api/products/$created.json.id", product(code: name, name: "Stale $name", version: 0), token)

        then:
        renamed.status == 200
        renamed.json == created.json + [name: "Renamed $name".toString(), ownerTeam: null, businessServiceId: 3,
                                        businessServiceName: 'Corporate Technology', version: 1,
                                        updatedAt: renamed.json.updatedAt]
        stale.status == 409
        stale.json.detail.contains('changed by someone else')

        when:
        api.put("/api/products/$created.json.id/change-profile", [version: null, template: templateJson(),
                                                                  tasks: tasksJson()], token)
        def change = create(renamed.json as Map)
        def deleted = api.delete("/api/products/$created.json.id", token)

        then:
        deleted.status == 204
        api.get("/api/products/$created.json.id").status == 404
        !(created.json.id in api.get('/api/change-profiles').json*.productId)
        api.get("/api/changes/$change.id").json.subMap('productId', 'productName') ==
                [productId: null, productName: "Renamed $name".toString()]
        api.delete("/api/products/$created.json.id", token).status == 404
    }

    def "a business service counts its products and changes and is deleted only when empty"() {
        given:
        def businessService = createBusinessService()
        def products = (1..2).collect {
            createProduct(product(code: uniqueCode(), name: "Product ${uniqueCode()}", businessServiceId: businessService.id))
        }
        def created = create(products[0])

        expect:
        [created.businessServiceId, created.businessServiceName] == [businessService.id, businessService.name]
        api.get('/api/business-services').json.find { it.id == businessService.id } ==
                businessService + [productCount: 2, changeCount: 1]
        api.delete("/api/business-services/$businessService.id", token).json.detail ==
                "$businessService.name still has 2 product(s). Move them to another business service first."

        when:
        products.each { api.put("/api/products/$it.id", product(code: it.code, name: it.name, version: it.version), token) }
        def refused = api.delete("/api/business-services/$businessService.id", token)
        def empty = createBusinessService()

        then:
        refused.status == 409
        refused.json.detail == "$businessService.name still owns 1 change(s), so it cannot be deleted."
        api.get('/api/business-services').json.find { it.id == businessService.id } ==
                businessService + [productCount: 0, changeCount: 1]
        api.delete("/api/business-services/$empty.id", token).status == 204
        api.get('/api/business-services').json.every { it.id != empty.id }
    }

    private Map createBusinessService() {
        def response = api.post('/api/business-services', [name: "Business service ${uniqueCode()}"], token)
        assert response.status == 201: response
        response.json as Map
    }
}
