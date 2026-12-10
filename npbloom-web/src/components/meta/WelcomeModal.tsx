import { Button, Group, Modal, Space, Stack, Text } from '@mantine/core';
import Logo from './npbloom-logo.svg';

interface WelcomeModalProps {
  opened: boolean;
  onTourRequest: () => void;
  onDismiss: () => void;
}

/**
 * Modal shown to first-time users, offering a choice between taking the guided tour
 * and exploring the app on their own.
 */
const WelcomeModal = ({
  opened,
  onTourRequest,
  onDismiss,
}: WelcomeModalProps) =>
  <Modal
    opened={opened}
    centered
    size="lg"
    withCloseButton={false}
    closeOnClickOutside={false}
    closeOnEscape={false}
    className="Modal-product-info"
    title={<Group position="center" spacing="xl">
      <img src={Logo} height={80} alt="NPBloom logo" />
      <Text size="md">Syntax trees are fun again.</Text>
    </Group>}
    onClose={onDismiss}
  >
    <Stack>
      <Text weight={700}>
        Welcome to NPBloom!
      </Text>
      <Text>
        If you're new here, we recommend taking a short interactive tour.
      </Text>
      <div style={{ textAlign: 'center' }}>
        <Button size="md" onClick={onTourRequest} data-autofocus>Take the guided tour</Button>
      </div>
      <Space h="md" />
      <Text>
        Or, if you prefer to explore on your own, you can start using the app right away.
      </Text>
      <div style={{ textAlign: 'center' }}>
        <Button size="md" variant="default" onClick={onDismiss}>Let me try</Button>
      </div>
    </Stack>
  </Modal>;

export default WelcomeModal;
