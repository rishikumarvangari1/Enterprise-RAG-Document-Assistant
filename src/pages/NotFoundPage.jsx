import { Compass } from "lucide-react";
import PageHeader from "../components/layout/PageHeader";
import Panel from "../components/common/Panel";
import EmptyState from "../components/common/EmptyState";
import ButtonLink from "../components/common/ButtonLink";
import { ROUTES } from "../utils/constants";

function NotFoundPage() {
  return (
    <>
      <PageHeader title="Page not found" />
      <Panel>
        <EmptyState
          icon={Compass}
          title="This page does not exist"
          description="The address may be mistyped, or the page has moved."
          action={<ButtonLink to={ROUTES.DASHBOARD}>Back to the dashboard</ButtonLink>}
        />
      </Panel>
    </>
  );
}

export default NotFoundPage;
